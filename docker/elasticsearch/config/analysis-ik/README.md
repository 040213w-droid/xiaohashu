# IK 自定义词典与同义词

`custom/mydict.dic` 和 `custom/ext_stopword.dic` 用于 IK 本地扩展词典、停用词。

`IKAnalyzer.cfg.xml` 按教程第 21.7 节加载上面两个本地词典。

`custom/mydict_hot_update.dic` 对应教程第 21.8 节，由搜索服务
`GET /search/ext/dict` 接口读取并返回。响应包含 `ETag` 和 `Last-Modified`，IK 插件通过
`remote_ext_dict=http://host.docker.internal:8092/search/ext/dict` 定时判断词典是否发生变化。

`custom/synonyms.txt` 用于教程第 21.9 节的新索引同义词过滤器。创建索引时，将
`synonyms_path` 配置为 `analysis-ik/custom/synonyms.txt`。已有索引不能直接修改 analyzer，
需要新建索引并重建数据。

新增热词时，每行写入一个词并保存；IK 默认约每 60 秒检查一次远程词典是否变化。
