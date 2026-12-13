package com.quanxiaoha.xiaohashu.note.biz.domain.dataobject;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Date;


@AllArgsConstructor
@Builder
@Data
@NoArgsConstructor
public class TopicDO {
    private Long id;

    private String name;

    private Date createTime;

    private Date updateTime;

    private Boolean isDeleted;

}