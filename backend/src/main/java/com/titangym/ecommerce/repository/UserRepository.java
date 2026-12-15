package com.titangym.ecommerce.repository;

import com.titangym.ecommerce.model.UserEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.Optional;

public interface UserRepository extends JpaRepository<UserEntity, Long> {
    Optional<UserEntity> findByEmail(String email);
    boolean existsByEmail(String email);

    Optional<Object> findByUsername(String username);
    boolean existsByUsername(String username);

    Optional<UserEntity> findByUsernameOrEmail(String username, String email);

    Optional<UserEntity> findById(long userId);

    /**
     * Makes the listed users admins. Idempotent: users who are already admins are not touched.
     *
     * @return how many users were promoted
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update UserEntity u set u.role = com.titangym.ecommerce.model.UserRole.ADMIN "
            + "where u.username in :usernames and (u.role is null or u.role <> com.titangym.ecommerce.model.UserRole.ADMIN)")
    int promoteToAdmin(@Param("usernames") Collection<String> usernames);
}
