package com.ecom.ProductService.Repositories;

import com.ecom.ProductService.Models.StockReservation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface StockReservationRepository extends JpaRepository<StockReservation, Long> {
}
