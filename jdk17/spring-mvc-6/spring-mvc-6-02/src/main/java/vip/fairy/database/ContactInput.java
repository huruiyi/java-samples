package vip.fairy.database;

/**
 * 新增和修改的请求体，字段由服务层统一校验。
 * Request body for create and update, validated consistently by the service layer.
 */
public record ContactInput(String name, String email) {
}
