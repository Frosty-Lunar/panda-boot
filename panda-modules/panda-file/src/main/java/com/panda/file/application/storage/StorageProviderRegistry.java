package com.panda.file.application.storage;

import com.panda.common.exception.BusinessException;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import com.panda.file.application.port.StorageProvider;

@Component
public class StorageProviderRegistry {

    private final Map<String, StorageProvider> providers;

    public StorageProviderRegistry(List<StorageProvider> providers) {
        Map<String, StorageProvider> registered = new LinkedHashMap<>();
        for (StorageProvider provider : providers) {
            StorageProvider previous = registered.putIfAbsent(provider.storageType(), provider);
            if (previous != null) {
                throw new IllegalStateException("存储类型存在重复实现：" + provider.storageType());
            }
        }
        this.providers = Map.copyOf(registered);
    }

    public StorageProvider require(String storageType) {
        StorageProvider provider = providers.get(storageType);
        if (provider == null) {
            throw new BusinessException("暂不支持该存储类型！");
        }
        return provider;
    }

    public boolean supports(String storageType) {
        return providers.containsKey(storageType);
    }
}