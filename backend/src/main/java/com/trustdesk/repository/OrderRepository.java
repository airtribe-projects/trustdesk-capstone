package com.trustdesk.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.trustdesk.domain.Order;

public interface OrderRepository extends JpaRepository<Order, String> {
}
