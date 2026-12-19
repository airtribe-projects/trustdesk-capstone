package com.trustdesk.api;

import java.util.List;

import com.trustdesk.api.dto.CustomerWithOrdersResponse;
import com.trustdesk.service.CustomerService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/customers")
public class CustomerController {

    private final CustomerService customerService;

    public CustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    @GetMapping
    public List<CustomerWithOrdersResponse> list() {
        return customerService.listWithOrders();
    }
}
