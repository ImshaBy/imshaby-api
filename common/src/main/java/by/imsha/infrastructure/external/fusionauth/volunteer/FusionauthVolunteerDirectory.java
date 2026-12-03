package by.imsha.infrastructure.external.fusionauth.volunteer;

import api_specification.by.imsha.common.fusionauth.secured_client.api.FusionauthApiClient;
import api_specification.by.imsha.common.fusionauth.secured_client.model.SearchUsersRequest;
import api_specification.by.imsha.common.fusionauth.secured_client.model.SearchUsersRequestSearch;
import api_specification.by.imsha.common.fusionauth.secured_client.model.UsersSearchResponseUsersInner;
import api_specification.by.imsha.common.fusionauth.secured_client.model.UsersSearchResponseUsersInnerData;
import by.imsha.properties.FusionauthProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class FusionauthVolunteerDirectory {
    private static final String ROLE_VOLUNTEER = "Volunteer";

    private final FusionauthApiClient client;
    private final FusionauthProperties properties;

    public List<String> findVolunteerParishes() {
        List<String> parishNames = new ArrayList<>();
        int pageSize = properties.getUserSearchPagination();
        int startRow = 0;
        List<UsersSearchResponseUsersInner> users;
        do {
            users = client.searchUsers(SearchUsersRequest.builder()
                    .search(SearchUsersRequestSearch.builder()
                            .numberOfResults(pageSize)
                            .queryString("*")
                            .startRow(startRow)
                            .build())
                    .build()).getBody().getUsers();

            users.stream()
                    .flatMap(user -> Optional.ofNullable(user)
                            .filter(this::isVolunteer)
                            .map(UsersSearchResponseUsersInner::getData)
                            .map(UsersSearchResponseUsersInnerData::getParishes)
                            .stream())
                    .flatMap(parishes -> parishes.values().stream())
                    .forEach(parishNames::add);
            startRow += pageSize;
        } while (users.size() >= pageSize);
        return parishNames;
    }

    private boolean isVolunteer(UsersSearchResponseUsersInner user) {
        return user.getRegistrations().stream().anyMatch(registration ->
                registration.getApplicationId().equals(properties.getApplicationId())
                        && registration.getRoles().contains(ROLE_VOLUNTEER));
    }
}
