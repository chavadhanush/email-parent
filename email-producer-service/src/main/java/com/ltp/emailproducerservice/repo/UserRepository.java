package com.ltp.emailproducerservice.repo;

import com.ltp.emailproducerservice.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    List<User> findByActiveTrue();
    boolean existsByEmailIgnoreCase(String email);

    @Query("select u from User u where lower(u.email) in :emailsLower")
    List<User> findByEmailInLower(@Param("emailsLower") List<String> emailsLower);
}
