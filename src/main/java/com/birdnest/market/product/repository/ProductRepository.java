package com.birdnest.market.product.repository;

import com.birdnest.market.product.entity.Product;
import com.birdnest.market.product.entity.ProductCode;
import org.springframework.data.jpa.repository.JpaRepository;

/** Data access for {@link Product}. */
public interface ProductRepository extends JpaRepository<Product, ProductCode> {
}
