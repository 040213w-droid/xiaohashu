package com.quanxiaoha.xiaohashu.search.biz.canal;

import com.alibaba.otter.canal.protocol.CanalEntry;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class CanalScheduleTest {

    private final TestCanalSchedule schedule = new TestCanalSchedule();

    @Test
    void shouldRebuildPublicNoteAfterUpdate() throws Exception {
        schedule.processEntry(List.of(rowEntry("t_note", CanalEntry.EventType.UPDATE,
                Map.of("id", "1001", "status", "1", "visible", "0"))));

        // 普通公开笔记更新后，应回查完整数据并覆盖同业务 ID 的 ES 文档。
        assertEquals(1001L, schedule.rebuiltNoteId);
        assertNull(schedule.deletedDocumentId);
    }

    @Test
    void shouldDeletePrivateNoteDocument() throws Exception {
        schedule.processEntry(List.of(rowEntry("t_note", CanalEntry.EventType.UPDATE,
                Map.of("id", "1002", "status", "1", "visible", "1"))));

        // 私密笔记不能出现在搜索结果中，因此直接删除对应 ES 文档。
        assertEquals(1002L, schedule.deletedDocumentId);
        assertNull(schedule.rebuiltNoteId);
    }

    @Test
    void shouldDeleteNoteWithBeforeColumns() throws Exception {
        schedule.processEntry(List.of(rowEntry("t_note", CanalEntry.EventType.DELETE,
                Map.of("id", "1003"))));

        // Canal 的物理删除事件只有 beforeColumns，仍应正确取得旧主键并删除 ES 文档。
        assertEquals(1003L, schedule.deletedDocumentId);
        assertNull(schedule.rebuiltNoteId);
    }

    private CanalEntry.Entry rowEntry(String table, CanalEntry.EventType eventType,
                                      Map<String, String> columns) {
        CanalEntry.RowData.Builder rowData = CanalEntry.RowData.newBuilder();
        columns.forEach((name, value) -> {
            CanalEntry.Column column = CanalEntry.Column.newBuilder()
                    .setName(name).setValue(value).build();
            if (eventType == CanalEntry.EventType.DELETE) {
                rowData.addBeforeColumns(column);
            } else {
                rowData.addAfterColumns(column);
            }
        });
        CanalEntry.RowChange rowChange = CanalEntry.RowChange.newBuilder()
                .setEventType(eventType)
                .addRowDatas(rowData.build())
                .build();
        return CanalEntry.Entry.newBuilder()
                .setEntryType(CanalEntry.EntryType.ROWDATA)
                // 教程最终代码从 Header 读取事件类型，测试数据也按真实 Canal 结构写入 Header
                .setHeader(CanalEntry.Header.newBuilder()
                        .setTableName(table)
                        .setEventType(eventType)
                        .build())
                .setStoreValue(rowChange.toByteString())
                .build();
    }

    /** 测试替身只记录路由结果，不连接真实 Elasticsearch。 */
    private static class TestCanalSchedule extends CanalSchedule {
        private Long rebuiltNoteId;
        private Long deletedDocumentId;

        @Override
        void syncNoteIndex(Long noteId) {
            rebuiltNoteId = noteId;
        }

        @Override
        void deleteNoteDocument(String documentId) {
            deletedDocumentId = Long.valueOf(documentId);
        }
    }
}
