FROM docker.elastic.co/elasticsearch/elasticsearch:7.17.10

# 搜索索引使用 ik_max_word / ik_smart，因此镜像必须安装与 ES 版本完全一致的 IK 插件。
RUN elasticsearch-plugin install --batch https://get.infini.cloud/elasticsearch/analysis-ik/7.17.10
