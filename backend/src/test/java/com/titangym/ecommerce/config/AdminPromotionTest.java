package com.titangym.ecommerce.config;

import com.titangym.ecommerce.model.UserEntity;
import com.titangym.ecommerce.model.UserPrincipal;
import com.titangym.ecommerce.model.UserRole;
import com.titangym.ecommerce.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class AdminPromotionTest {

    private final UserRepository users = mock(UserRepository.class);

    @Test
    void promotesTheTrimmedDistinctListedUsernames() {
        new AdminPromotion(users, " test-admin, ,test-owner,test-admin ").run(null);

        verify(users).promoteToAdmin(List.of("test-admin", "test-owner"));
    }

    @Test
    void emptySettingPromotesNobody() {
        new AdminPromotion(users, "").run(null);
        new AdminPromotion(users, null).run(null);

        verifyNoInteractions(users);
    }

    @Test
    void authoritiesFollowTheRoleAndAMissingRoleIsUser() {
        UserEntity admin = new UserEntity(1L, "test-admin", "hashed", "a@example.test");
        admin.setRole(UserRole.ADMIN);
        UserEntity legacy = new UserEntity(2L, "test-legacy", "hashed", "l@example.test");
        legacy.setRole(null);

        assertThat(new UserPrincipal(admin).getAuthorities()).extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_ADMIN");
        assertThat(new UserPrincipal(legacy).getAuthorities()).extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_USER");
        assertThat(new UserEntity("test-new", "hashed", "n@example.test").getRole()).isEqualTo(UserRole.USER);
    }
}
