SELECT n.id,
       n.title,
       n.topic_name AS topic,
       n.type,
       n.img_uris,
       DATE_FORMAT(n.create_time, '%Y-%m-%d %H:%i:%s') AS create_time,
       DATE_FORMAT(n.update_time, '%Y-%m-%d %H:%i:%s') AS update_time,
       GREATEST(n.update_time, IFNULL(u.update_time, n.update_time)) AS tracking_time,
       u.nickname AS creator_nickname,
       u.avatar AS creator_avatar,
       IFNULL(nc.like_total, 0) AS like_total,
       IFNULL(nc.collect_total, 0) AS collect_total,
       IFNULL(nc.comment_total, 0) AS comment_total
FROM t_note n
LEFT JOIN t_user u ON n.creator_id = u.id
LEFT JOIN t_note_count nc ON n.id = nc.note_id
WHERE n.visible = 0
  AND n.`status` = 1
  AND (n.update_time > :sql_last_value OR u.update_time > :sql_last_value)
ORDER BY n.update_time, n.id
