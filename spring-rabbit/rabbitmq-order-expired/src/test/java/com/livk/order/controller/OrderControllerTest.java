/*
 * Copyright 2021-present the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.livk.order.controller;

import com.livk.order.OrderApp;
import com.livk.order.domain.CreateOrderCommand;
import com.livk.order.domain.OrderStatus;
import com.livk.order.domain.OrderView;
import com.livk.order.service.OrderService;
import com.livk.testcontainers.DockerImageNames;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.rabbitmq.RabbitMQContainer;
import org.testcontainers.shaded.org.awaitility.Awaitility;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @author livk
 */
@SpringBootTest(classes = OrderApp.class)
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true, parallel = true)
class OrderControllerTest {

	@Container
	@ServiceConnection
	static final RabbitMQContainer rabbit = new RabbitMQContainer(DockerImageNames.rabbitmq("4.4"))
		.withStartupTimeout(Duration.ofMinutes(4));

	@DynamicPropertySource
	static void properties(DynamicPropertyRegistry registry) {
		registry.add("spring.amqp.rabbitmq.host", rabbit::getHost);
		registry.add("spring.amqp.rabbitmq.port", rabbit::getAmqpPort);
		registry.add("spring.amqp.rabbitmq.username", rabbit::getAdminUsername);
		registry.add("spring.amqp.rabbitmq.password", rabbit::getAdminPassword);
		registry.add("order.pay-timeout", () -> "3s");
	}

	@Autowired
	MockMvcTester tester;

	@Autowired
	OrderService orderService;

	@Test
	void testCreate() {
		this.tester.post()
			.uri("/orders")
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"productCode\":\"SKU-1\",\"quantity\":1}")
			.assertThat()
			.hasStatus(HttpStatus.CREATED);
	}

	@Test
	void testCancelUnpaidOrder() {
		OrderView created = this.orderService.createOrder(new CreateOrderCommand("SKU-1", 1));

		Awaitility.await()
			.during(Duration.ofSeconds(1))
			.atMost(Duration.ofSeconds(4))
			.until(() -> this.orderService.get(created.id()).status() == OrderStatus.UNPAID);

		Awaitility.await()
			.atMost(Duration.ofSeconds(20))
			.untilAsserted(
					() -> assertThat(this.orderService.get(created.id()).status()).isEqualTo(OrderStatus.CANCELLED));
	}

	@Test
	void testPaidOrder() {
		OrderView created = this.orderService.createOrder(new CreateOrderCommand("SKU-2", 1));

		this.tester.post().uri("/orders/{id}/pay", created.id()).assertThat().hasStatusOk();

		Awaitility.await()
			.pollDelay(Duration.ofSeconds(5))
			.atMost(Duration.ofSeconds(20))
			.untilAsserted(() -> assertThat(this.orderService.get(created.id()).status()).isEqualTo(OrderStatus.PAID));
	}

	@Test
	void testRepeatPay() {
		OrderView created = this.orderService.createOrder(new CreateOrderCommand("SKU-3", 1));
		this.orderService.pay(created.id());

		this.tester.post().uri("/orders/{id}/pay", created.id()).assertThat().hasStatus(HttpStatus.CONFLICT);
	}

}
