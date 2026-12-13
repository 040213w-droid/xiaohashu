package com.quanxiaoha.xiaohashu.search.biz.canal;

import com.alibaba.otter.canal.client.CanalConnector;
import com.alibaba.otter.canal.protocol.CanalEntry;
import com.alibaba.otter.canal.protocol.Message;
import com.quanxiaoha.framework.common.enums.StatusEnum;
import com.quanxiaoha.xiaohashu.search.biz.domain.mapper.SelectMapper;
import com.quanxiaoha.xiaohashu.search.biz.enums.NoteStatusEnum;
import com.quanxiaoha.xiaohashu.search.biz.enums.NoteVisibleEnum;
import com.quanxiaoha.xiaohashu.search.biz.index.NoteIndex;
import com.quanxiaoha.xiaohashu.search.biz.index.UserIndex;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.elasticsearch.action.bulk.BulkRequest;
import org.elasticsearch.action.delete.DeleteRequest;
import org.elasticsearch.action.index.IndexRequest;
import org.elasticsearch.client.RequestOptions;
import org.elasticsearch.client.RestHighLevelClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

/**
 * Canal 数据消费调度类，对应教程第 22.2～22.4 节。
 */
@Component
@Slf4j
public class CanalSchedule implements Runnable {

    @Resource
    private CanalProperties canalProperties;
    @Resource
    private CanalConnector canalConnector;
    @Resource
    private RestHighLevelClient restHighLevelClient;
    @Resource
    private SelectMapper selectMapper;

    /** 每隔 100ms 主动拉取一批 Binlog 数据。 */
    @Override
    @Scheduled(fixedDelay = 100)
    public void run() {
        // 初始化批次 ID，-1 表示未开始或未获取到数据
        long batchId = -1L;
        try {
            // 不自动确认，等待本批业务与 ES 写入全部完成后再 ack
            Message message = canalConnector.getWithoutAck(canalProperties.getBatchSize());
            batchId = message.getId();
            long size = message.getEntries().size();

            if (batchId == -1L || size == 0L) {
                try {
                    // 拉取数据为空，休眠 1s，防止频繁拉取
                    TimeUnit.SECONDS.sleep(1L);
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                }
            } else {
                processEntry(message.getEntries());
            }

            if (batchId != -1L) {
                // 只有 Canal 真正返回了批次 ID 才提交位点，避免向服务端确认无效批次。
                canalConnector.ack(batchId);
            }
        } catch (Exception exception) {
            log.error("消费 Canal 批次数据异常", exception);
            if (batchId != -1L) {
                // 出现异常时回滚有效位点，使尚未完成的批次能够被重新消费。
                canalConnector.rollback(batchId);
            }
        }
    }

    /**
     * 处理一批 Canal 行数据。
     *
     * @param entries Canal 数据条目
     */
    void processEntry(List<CanalEntry.Entry> entries) throws Exception {
        for (CanalEntry.Entry entry : entries) {
            // 只处理 ROWDATA，忽略事务开始、事务结束等类型
            if (entry.getEntryType() != CanalEntry.EntryType.ROWDATA) {
                continue;
            }

            CanalEntry.EventType eventType = entry.getHeader().getEventType();
            String database = entry.getHeader().getSchemaName();
            String table = entry.getHeader().getTableName();
            CanalEntry.RowChange rowChange = CanalEntry.RowChange.parseFrom(entry.getStoreValue());

            for (CanalEntry.RowData rowData : rowChange.getRowDatasList()) {
                // DELETE 没有 afterColumns，必须从 beforeColumns 取得旧主键；否则会因取不到 id
                // 而不断回滚同一批次，最终卡死整个搜索索引同步链路。
                List<CanalEntry.Column> columns = eventType == CanalEntry.EventType.DELETE
                        ? rowData.getBeforeColumnsList()
                        : rowData.getAfterColumnsList();
                Map<String, Object> columnMap = parseColumns2Map(columns);
                log.info("EventType: {}, Database: {}, Table: {}, Columns: {}",
                        eventType, database, table, columnMap);
                processEvent(columnMap, table, eventType);
            }
        }
    }

    /** 将 Canal 列集合转换成 Map，便于按照数据库字段名取值。 */
    private Map<String, Object> parseColumns2Map(List<CanalEntry.Column> columns) {
        Map<String, Object> map = new HashMap<>();
        columns.forEach(column -> {
            if (Objects.nonNull(column)) {
                map.put(column.getName(), column.getValue());
            }
        });
        return map;
    }

    /** 按表名路由事件。 */
    private void processEvent(Map<String, Object> columnMap, String table,
                              CanalEntry.EventType eventType) throws Exception {
        switch (table) {
            case "t_note" -> handleNoteEvent(columnMap, eventType);
            case "t_user" -> handleUserEvent(columnMap, eventType);
            default -> log.warn("Table: {} not support", table);
        }
    }

    /** 处理笔记新增、修改、逻辑删除和下架事件。 */
    private void handleNoteEvent(Map<String, Object> columnMap,
                                 CanalEntry.EventType eventType) throws Exception {
        Long noteId = parseRequiredId(columnMap, "t_note");
        if (noteId == null) {
            return;
        }

        switch (eventType) {
            case INSERT -> syncNoteIndex(noteId);
            // 物理删除后 MySQL 已经查不到完整记录，因此直接按旧主键删除 ES 文档。
            case DELETE -> deleteNoteDocument(String.valueOf(noteId));
            case UPDATE -> {
                Integer status = Integer.parseInt(columnMap.get("status").toString());
                Integer visible = Integer.parseInt(columnMap.get("visible").toString());

                if (Objects.equals(status, NoteStatusEnum.NORMAL.getCode())
                        && Objects.equals(visible, NoteVisibleEnum.PUBLIC.getCode())) {
                    // 正常公开笔记执行全字段覆盖更新
                    syncNoteIndex(noteId);
                } else if (Objects.equals(visible, NoteVisibleEnum.PRIVATE.getCode())
                        || Objects.equals(status, NoteStatusEnum.DELETED.getCode())
                        || Objects.equals(status, NoteStatusEnum.DOWNED.getCode())) {
                    deleteNoteDocument(String.valueOf(noteId));
                }
            }
            default -> log.warn("Unhandled event type for t_note: {}", eventType);
        }
    }

    /**
     * 处理用户表事件
     *
     * @param columnMap Canal 解析出的用户表字段
     * @param eventType 事件类型
     */
    private void handleUserEvent(Map<String, Object> columnMap,
                                 CanalEntry.EventType eventType) throws Exception {
        Long userId = parseRequiredId(columnMap, "t_user");
        if (userId == null) {
            return;
        }

        switch (eventType) {
            case INSERT -> syncUserIndex(userId);
            // 用户物理删除时同步移除搜索文档，防止搜索结果残留已删除账号。
            case DELETE -> deleteUserDocument(String.valueOf(userId));
            case UPDATE -> {
                Integer status = Integer.parseInt(columnMap.get("status").toString());
                Integer isDeleted = Integer.parseInt(columnMap.get("is_deleted").toString());

                if (Objects.equals(status, StatusEnum.ENABLE.getValue())
                        && Objects.equals(isDeleted, 0)) {
                    // 更新用户索引、笔记索引
                    syncNotesIndexAndUserIndex(userId);
                } else if (Objects.equals(status, StatusEnum.DISABLED.getValue())
                        || Objects.equals(isDeleted, 1)) {
                    deleteUserDocument(String.valueOf(userId));
                }
            }
            default -> log.warn("Unhandled event type for t_user: {}", eventType);
        }
    }

    /**
     * 安全读取 Canal 行事件的业务主键。
     * 缺少主键的数据无法定位 ES 文档，记录告警并跳过比无限回滚同一批次更安全。
     */
    private Long parseRequiredId(Map<String, Object> columnMap, String table) {
        Object id = columnMap.get("id");
        if (id == null || id.toString().isBlank()) {
            log.error("忽略缺少主键的 Canal 行事件，table={}, columns={}", table, columnMap);
            return null;
        }
        return Long.parseLong(id.toString());
    }

    /** 查询 MySQL 完整字段并同步单篇笔记索引。 */
    void syncNoteIndex(Long noteId) throws Exception {
        List<Map<String, Object>> result = selectMapper.selectEsNoteIndexData(noteId, null);
        for (Map<String, Object> recordMap : result) {
            IndexRequest indexRequest = new IndexRequest(NoteIndex.NAME)
                    .id(String.valueOf(recordMap.get(NoteIndex.FIELD_NOTE_ID)))
                    .source(recordMap);
            restHighLevelClient.index(indexRequest, RequestOptions.DEFAULT);
        }
    }

    /**
     * 同步用户索引
     *
     * @param userId 用户 ID
     */
    private void syncUserIndex(Long userId) throws Exception {
        // 1. 同步用户索引
        List<Map<String, Object>> userResult = selectMapper.selectEsUserIndexData(userId);

        // 遍历查询结果，将每条记录同步到 Elasticsearch
        for (Map<String, Object> recordMap : userResult) {
            // 创建索引请求对象，指定索引名称
            IndexRequest indexRequest = new IndexRequest(UserIndex.NAME);
            // 设置文档 ID，使用查询结果中的用户主键
            indexRequest.id(String.valueOf(recordMap.get(UserIndex.FIELD_USER_ID)));
            // 设置文档内容
            indexRequest.source(recordMap);
            // 将数据写入 Elasticsearch 索引
            restHighLevelClient.index(indexRequest, RequestOptions.DEFAULT);
        }
    }

    /**
     * 同步用户索引、笔记索引（可能是多条）
     *
     * @param userId 用户 ID
     */
    private void syncNotesIndexAndUserIndex(Long userId) throws Exception {
        // 创建一个 BulkRequest
        BulkRequest bulkRequest = new BulkRequest();

        // 1. 用户索引
        List<Map<String, Object>> userResult = selectMapper.selectEsUserIndexData(userId);
        for (Map<String, Object> recordMap : userResult) {
            IndexRequest indexRequest = new IndexRequest(UserIndex.NAME);
            indexRequest.id(String.valueOf(recordMap.get(UserIndex.FIELD_USER_ID)));
            indexRequest.source(recordMap);
            // 将每个 IndexRequest 加入 BulkRequest
            bulkRequest.add(indexRequest);
        }

        // 2. 笔记索引
        List<Map<String, Object>> noteResult = selectMapper.selectEsNoteIndexData(null, userId);
        for (Map<String, Object> recordMap : noteResult) {
            IndexRequest indexRequest = new IndexRequest(NoteIndex.NAME);
            indexRequest.id(String.valueOf(recordMap.get(NoteIndex.FIELD_NOTE_ID)));
            indexRequest.source(recordMap);
            bulkRequest.add(indexRequest);
        }

        // 执行批量请求
        restHighLevelClient.bulk(bulkRequest, RequestOptions.DEFAULT);
    }

    /** 删除指定 ID 的笔记文档。 */
    void deleteNoteDocument(String documentId) throws Exception {
        DeleteRequest deleteRequest = new DeleteRequest(NoteIndex.NAME, documentId);
        restHighLevelClient.delete(deleteRequest, RequestOptions.DEFAULT);
    }

    /**
     * 删除指定 ID 的用户文档
     *
     * @param documentId ES 用户文档 ID
     */
    private void deleteUserDocument(String documentId) throws Exception {
        // 创建删除请求对象，指定索引名称和文档 ID
        DeleteRequest deleteRequest = new DeleteRequest(UserIndex.NAME, documentId);
        // 执行删除操作，将指定文档从 Elasticsearch 索引中删除
        restHighLevelClient.delete(deleteRequest, RequestOptions.DEFAULT);
    }
}
