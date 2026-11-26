package com.farmtomarket.product.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.farmtomarket.product.entity.Currency;

public interface CurrencyRepository extends JpaRepository<Currency, String> {

    List<Currency> findAllByOrderByCodeAsc();
}
