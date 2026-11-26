package com.farmtomarket.user.repository;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.farmtomarket.common.enums.UserStatus;
import com.farmtomarket.user.entity.User;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    @EntityGraph(attributePaths = {"roles", "roles.permissions"})
    @Query("select u from User u where lower(u.email) = lower(:email)")
    Optional<User> findDetailedByEmail(@Param("email") String email);

    @EntityGraph(attributePaths = {"roles", "roles.permissions"})
    @Query("select u from User u where u.id = :id")
    Optional<User> findDetailedById(@Param("id") Long id);

    @EntityGraph(attributePaths = {"roles", "roles.permissions"})
    @Query("select u from User u where u.publicId = :publicId")
    Optional<User> findDetailedByPublicId(@Param("publicId") java.util.UUID publicId);

    @Query("select count(distinct u) from User u join u.roles r where r.code = :roleCode")
    long countByRoleCode(@Param("roleCode") String roleCode);

    @Query("""
            select distinct u from User u join u.roles r
            where (:q is null or lower(u.email) like :q or lower(u.firstName) like :q or lower(u.lastName) like :q)
              and (:status is null or u.status = :status)
              and (:roleCode is null or r.code = :roleCode)
            """)
    Page<User> search(@Param("q") String q,
                      @Param("status") UserStatus status,
                      @Param("roleCode") String roleCode,
                      Pageable pageable);
}
