package com.trustdesk.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.trustdesk.domain.Customer;

public interface CustomerRepository extends JpaRepository<Customer, String> {
}
