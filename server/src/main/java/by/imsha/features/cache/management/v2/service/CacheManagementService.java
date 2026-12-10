package by.imsha.features.cache.management.v2.service;

import by.imsha.features.cache.CacheService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import static by.imsha.features.cache.management.v2.FeatureMetadata.COMPONENT_VERSION;

@Service("cacheManagementService" + COMPONENT_VERSION)
@RequiredArgsConstructor
@Slf4j
public class CacheManagementService {
    private final CacheService cacheService;

    public void clearCache() {
        cacheService.clearAllCache();
        log.info("Кэш успешно очищен");
    }
}
