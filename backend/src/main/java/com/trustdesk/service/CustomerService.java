package com.trustdesk.service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.trustdesk.api.dto.CustomerWithOrdersResponse;
import com.trustdesk.domain.Order;
import com.trustdesk.repository.CustomerRepository;
import com.trustdesk.repository.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomerService {

    private final CustomerRepository customerRepository;
    private final OrderRepository orderRepository;
    private final DtoMapper dtoMapper;

    public CustomerService(CustomerRepository customerRepository,
                           OrderRepository orderRepository,
                           DtoMapper dtoMapper) {
        this.customerRepository = customerRepository;
        this.orderRepository = orderRepository;
        this.dtoMapper = dtoMapper;
    }

    @Transactional(readOnly = true)
    public List<CustomerWithOrdersResponse> listWithOrders() {
        Map<String, List<Order>> ordersByCustomer = orderRepository.findAll().stream()
                .collect(Collectors.groupingBy(order -> order.getCustomer().getCustomerId()));
        return customerRepository.findAll().stream()
                .map(customer -> new CustomerWithOrdersResponse(
                        customer.getCustomerId(), customer.getName(), customer.getEmail(),
                        customer.getTier(), customer.getCountry(), customer.getCreatedAt(),
                        customer.isVerified(), customer.getTags(),
                        ordersByCustomer.getOrDefault(customer.getCustomerId(), List.of()).stream()
                                .map(dtoMapper::toResponse).toList()))
                .toList();
    }
}
