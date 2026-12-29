package com.panda.file.infrastructure.storage.s3;

/**
 * 对象存储 Secret 读取服务。
 *
 * <p>当前 schema 子任务按“不回显、空值不覆盖”交付，运行时默认直接使用入库值；后续如接入加密，替换该接口实现即可。</p>
 */
public interface ObjectStorageSecretService {

    /**
     * 将存储字段转换为 AWS SDK 可用的 Secret。
     *
     * @param storedSecret 数据库存储值
     * @return 可用于签名的 Secret
     */
    String resolveSecret(String storedSecret);
}
