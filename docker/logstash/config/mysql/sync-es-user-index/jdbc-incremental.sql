SELECT u.id,
       u.nickname,
       u.avatar,
       u.xiaohashu_id,
       IFNULL(uc.note_total, 0) AS note_total,
       IFNULL(uc.fans_total, 0) AS fans_total,
       DATE_FORMAT(u.update_time, '%Y-%m-%d %H:%i:%s') AS update_time
FROM t_user u
LEFT JOIN t_user_count uc ON u.id = uc.user_id
WHERE u.`status` = 0
  AND u.is_deleted = 0
  AND u.update_time > :sql_last_value
ORDER BY u.update_time, u.id
