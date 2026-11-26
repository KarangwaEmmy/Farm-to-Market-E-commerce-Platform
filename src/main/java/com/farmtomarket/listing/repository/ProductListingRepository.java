package com.farmtomarket.listing.repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.farmtomarket.common.enums.ListingStatus;
import com.farmtomarket.listing.dto.ListingSummaryResponse;
import com.farmtomarket.listing.entity.ProductListing;

public interface ProductListingRepository extends JpaRepository<ProductListing, Long> {

    @EntityGraph(attributePaths = {"product", "product.category", "product.grade", "farm",
            "farmer", "farmer.user", "unit", "priceTiers"})
    Optional<ProductListing> findByPublicId(UUID publicId);

    @EntityGraph(attributePaths = {"product", "product.category", "product.grade", "farm", "unit",
            "priceTiers"})
    @Query("select l from ProductListing l where l.farmer.id = :farmerId and (:status is null or l.status = :status)")
    Page<ProductListing> findFarmerListings(@Param("farmerId") Long farmerId,
                                            @Param("status") ListingStatus status,
                                            Pageable pageable);

    boolean existsByFarmId(Long farmId);

    boolean existsByProductId(Long productId);

    long countByStatus(ListingStatus status);

    long countByFarmerIdAndStatus(Long farmerId, ListingStatus status);

    long countByFarmerId(Long farmerId);

    @Query(value = """
            select new com.farmtomarket.listing.dto.ListingSummaryResponse(
                l.publicId, l.title, p.name, c.name, f.name, f.district, fp.businessName, fp.publicId,
                l.basePrice, l.currency, u.code, (i.quantityOnHand - i.quantityReserved),
                l.minOrderQuantity, l.maxOrderQuantity, l.harvestDate, l.imageUrl, p.organic, g.label,
                l.featured, l.soldQuantity, l.publishedAt)
            from ProductListing l
            join l.product p
            join p.category c
            join p.grade g
            join l.farm f
            join l.farmer fp
            join l.unit u
            join Inventory i on i.listing = l
            where l.status = com.farmtomarket.common.enums.ListingStatus.APPROVED
              and (l.expiryDate is null or l.expiryDate >= current_date)
              and (:q is null or lower(l.title) like :q or lower(p.name) like :q
                   or lower(f.name) like :q or lower(fp.businessName) like :q or lower(f.district) like :q)
              and (:categoryFilter = false or c.id in :categoryIds)
              and (:farmerId is null or fp.publicId = :farmerId)
              and (:district is null or lower(f.district) = :district)
              and (:organic is null or p.organic = :organic)
              and (:gradeId is null or g.id = :gradeId)
              and (:featured is null or l.featured = :featured)
              and (:minPrice is null or l.basePrice >= :minPrice)
              and (:maxPrice is null or l.basePrice <= :maxPrice)
              and (:inStock = false or (i.quantityOnHand - i.quantityReserved) > 0)
            """,
            countQuery = """
            select count(l)
            from ProductListing l
            join l.product p
            join p.category c
            join p.grade g
            join l.farm f
            join l.farmer fp
            join l.unit u
            join Inventory i on i.listing = l
            where l.status = com.farmtomarket.common.enums.ListingStatus.APPROVED
              and (l.expiryDate is null or l.expiryDate >= current_date)
              and (:q is null or lower(l.title) like :q or lower(p.name) like :q
                   or lower(f.name) like :q or lower(fp.businessName) like :q or lower(f.district) like :q)
              and (:categoryFilter = false or c.id in :categoryIds)
              and (:farmerId is null or fp.publicId = :farmerId)
              and (:district is null or lower(f.district) = :district)
              and (:organic is null or p.organic = :organic)
              and (:gradeId is null or g.id = :gradeId)
              and (:featured is null or l.featured = :featured)
              and (:minPrice is null or l.basePrice >= :minPrice)
              and (:maxPrice is null or l.basePrice <= :maxPrice)
              and (:inStock = false or (i.quantityOnHand - i.quantityReserved) > 0)
            """)
    Page<ListingSummaryResponse> search(@Param("q") String q,
                                        @Param("categoryFilter") boolean categoryFilter,
                                        @Param("categoryIds") List<Long> categoryIds,
                                        @Param("farmerId") UUID farmerId,
                                        @Param("district") String district,
                                        @Param("organic") Boolean organic,
                                        @Param("gradeId") Long gradeId,
                                        @Param("featured") Boolean featured,
                                        @Param("minPrice") BigDecimal minPrice,
                                        @Param("maxPrice") BigDecimal maxPrice,
                                        @Param("inStock") boolean inStock,
                                        Pageable pageable);

    @Query("""
            select count(l) from ProductListing l
            where l.status = com.farmtomarket.common.enums.ListingStatus.APPROVED
              and (l.expiryDate is null or l.expiryDate >= current_date)
            """)
    long countActive();
}
