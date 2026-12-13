package com.quanxiaoha.xiaohashu.count.dto.req;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 批量查询用户计数的请求参数。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FindUserCountsByIdsReqDTO {

    /** 一页粉丝列表最多十条，限制数量可避免超长 IN 查询。 */
    @NotNull(message = "用户 ID 集合不能为空")
    @Size(min = 1, max = 10, message = "用户 ID 集合大小必须在 1 到 10 之间")
    private List<Long> ids;
}
