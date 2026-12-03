package by.imsha.domain.parish.service;


import by.imsha.domain.LocalizedParish;
import by.imsha.infrastructure.persistence.parish.entity.Parish;
import by.imsha.domain.dto.ParishInfo;
import by.imsha.domain.dto.mapper.ParishInfoMapper;
import by.imsha.infrastructure.persistence.parish.service.ParishPersistenceService;
import by.imsha.infrastructure.persistence.parish.projection.ParishExpirationInfo;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static by.imsha.utils.Constants.LIMIT;
import static by.imsha.utils.Constants.PAGE;

@Service
public class ParishDomainService {

    @Autowired
    private ParishInfoMapper parishInfoMapper;

    private static Logger logger = LoggerFactory.getLogger(ParishDomainService.class);

    @Autowired
    private ParishPersistenceService persistence;

    public Parish createParish(Parish parish){
        return persistence.save(parish);
    }

    public Parish getParishByUser(String userId){
        return persistence.findByUserId(userId);
    }

    public Optional<Parish> getParishForUpdate(String id) {
        return persistence.findByIdForUpdate(id);
    }

    public Optional<Parish> getParish(String id){
        return persistence.findById(id);
    }

    public List<Parish> search(String filter){
        // TODO can be added default sorting
        return search(filter, PAGE, LIMIT, null);
    }

    public List<Parish> search(String filter, int offset, int limit, String sort){
        if(StringUtils.isBlank(filter)){
            if(logger.isInfoEnabled()){
                logger.info("No searching parishes: query is blank");
            }
            return null;
        }

        return persistence.search(filter, offset, limit, sort);
    }





    //    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public Parish updateParish(ParishInfo parishInfo, Parish parishToUpdate){
        parishInfoMapper.updateParishFromDTO(parishInfo, parishToUpdate);
        return persistence.save(parishToUpdate);
    }

    public Parish updateParish(Parish parishToUpdate){
        return persistence.save(parishToUpdate);
    }

    public Parish updateLocalizedParishInfo(LocalizedParish localizedParishInput, Parish parish){
        LocalizedParish currentParishInfo = (LocalizedParish)parish.getLocalizedInfo().get(localizedParishInput.getLang());
        if(currentParishInfo != null){
            parishInfoMapper.updateLocalizedParishFromDTO(localizedParishInput, currentParishInfo);
        }else{
            parish.getLocalizedInfo().put(localizedParishInput.getLang(), localizedParishInput);
        }
        return updateParish(parish);
    }

    //TODO enable for production env
//    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public void removeParish(String id){
        persistence.deleteParishById(id);
    }


    @Cacheable(cacheNames = "pendingParishes", key = "'parishCity:' + #cityId")
    public Set<String> getNotApprovedParishIds(final String cityId) {
        return persistence.findIdsByCityAndStateNot(cityId, Parish.State.APPROVED);
    }

    public List<Parish> findApprovedByCityId(String cityId) {
        return persistence.findByCityIdAndState(cityId, Parish.State.APPROVED);
    }

    public List<Parish> findAllNotApprovedAndNotDisabled() {
        return persistence.findAllNotApprovedAndNotDisabled();
    }

    public List<Parish> findInactiveForMap() {
        return persistence.findAllExceptApproved();
    }

    public Optional<Parish> findParishByKey(final String key) {
        return persistence.findParishByKey(key);
    }

    public ParishExpirationInfo getParishExpirationInfo() {
        return persistence.getParishExpirationData(LocalDateTime.now());
    }
}
