package com.tva.startrail.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户信息响应
 *
 * 接口契约：id 为 64 位雪花号，必须以 JSON 字符串传输。
 */
@Data
@Schema(description = "用户信息")
public class UserVO {

    @Schema(type = "string", description = "用户 ID（64 位雪花号，字符串传输）", example = "2126287008167923714")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @Schema(description = "登录账号")
    private String username;

    @Schema(description = "昵称")
    private String nickname;

    @Schema(description = "绑定邮箱")
    private String email;

    @Schema(description = "注册时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;
}
