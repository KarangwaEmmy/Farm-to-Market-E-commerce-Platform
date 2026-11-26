package com.farmtomarket.auth.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.farmtomarket.auth.entity.LoginHistory;

public interface LoginHistoryRepository extends JpaRepository<LoginHistory, Long> {
}
