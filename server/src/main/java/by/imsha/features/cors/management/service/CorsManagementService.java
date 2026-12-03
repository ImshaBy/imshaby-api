package by.imsha.features.cors.management.service;

import by.imsha.infrastructure.persistence.cors.entity.Cors;
import by.imsha.domain.dto.CorsInfo;
import by.imsha.domain.dto.UpdateEntityInfo;
import by.imsha.domain.dto.mapper.CorsMapper;
import by.imsha.exception.ResourceNotFoundException;
import by.imsha.domain.cors.service.CorsDomainService;
import org.springframework.data.domain.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CorsManagementService {

    private final CorsDomainService corsConfigService;
    private final CorsMapper corsMapper;

    public Cors createCors(CorsInfo corsInfo) {
        return this.corsConfigService.create(
                        Cors.builder()
                                .origin(corsInfo.getOrigin())
                                .build()
                );
    }

    public Page<Cors> getAllCors(int page, int size) {
        return this.corsConfigService.getAll(page, size);
    }

    public Cors getCors(String id) {
        return this.corsConfigService.get(id)
                .orElseThrow(ResourceNotFoundException::new);
    }

    public UpdateEntityInfo updateCors(String id, CorsInfo corsInfo) {
        final Cors cors = this.corsConfigService.get(id)
                .orElseThrow(ResourceNotFoundException::new);

        corsMapper.updateCorsFromDTO(corsInfo, cors);

        final Cors updateCors = this.corsConfigService.update(cors);

        return new UpdateEntityInfo(updateCors.getId(), UpdateEntityInfo.STATUS.UPDATED);
    }

    public UpdateEntityInfo deleteCors(String id) {
        if (!this.corsConfigService.get(id).isPresent()) {
            throw new ResourceNotFoundException();
        }

        this.corsConfigService.remove(id);

        return new UpdateEntityInfo(id, UpdateEntityInfo.STATUS.DELETED);
    }
}
