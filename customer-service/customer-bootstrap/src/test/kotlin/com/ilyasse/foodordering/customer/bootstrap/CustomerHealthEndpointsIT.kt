package com.ilyasse.foodordering.customer.bootstrap

import com.ilyasse.foodordering.common.test.HealthEndpointsIT

/** Makes sure that Kubernetes can probe customer-service. */
class CustomerHealthEndpointsIT : HealthEndpointsIT(
    application = CustomerServiceApplication::class.java,
    schema = "customer",
)
