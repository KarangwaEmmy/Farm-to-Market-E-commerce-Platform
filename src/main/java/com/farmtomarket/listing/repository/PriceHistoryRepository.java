package com.farmtomarket.listing.repository;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.farmtomarket.listing.entity.PriceHistory;

public interface PriceHistoryRepository extends JpaRepository<PriceHistory, Long> {

    @EntityGraph(attributePaths = {"createdBy"})
    List<PriceHistory> findByListingIdOrderByEffectiveFromDesc(Long listingId);

    void deleteByListingId(Long listingId);
}
