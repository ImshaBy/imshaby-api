package by.imsha.features.cache.management.v2.controller;

class CacheControllerMockMvcIT extends by.imsha.rest.CacheControllerMockMvcIT {
    @Override
    protected String clearPath() {
        return "/api/v2/cache/clear";
    }
}
