package vip.fairy.database;

/**
 * 联系人查询结果；时间转为 ISO 文本，便于现有 JSON 转换器直接输出。
 * Contact query result with ISO timestamp text for the existing JSON converter.
 */
public record Contact(long id, String name, String email, String createdAt) {
}
