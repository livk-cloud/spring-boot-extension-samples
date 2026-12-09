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

package com.livk.order.service;

import com.livk.order.config.OrderProperties;
import com.livk.order.domain.CreateOrderCommand;
import com.livk.order.domain.Order;
import com.livk.order.domain.OrderView;
import com.livk.order.message.OrderTimeoutMessage;
import com.livk.order.message.OrderTimeoutPublisher;
import com.livk.order.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

/**
 * @author livk
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {

	private final OrderRepository orderRepository;

	private final OrderTimeoutPublisher orderTimeoutPublisher;

	private final OrderProperties orderProperties;

	public OrderView createOrder(CreateOrderCommand command) {
		if (command == null || command.productCode() == null || command.productCode().isBlank()
				|| command.quantity() <= 0) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"productCode and a positive quantity are required");
		}
		Order order = this.orderRepository.save(Order.create(command));
		OrderView view;
		synchronized (order) {
			view = OrderView.from(order);
		}
		Duration timeout = this.orderProperties.getPayTimeout();
		if (timeout == null || timeout.isZero() || timeout.isNegative()) {
			throw new IllegalStateException("order.pay-timeout must be positive");
		}
		Instant deliveryTime = Instant.now().plus(timeout);
		this.orderTimeoutPublisher.publish(new OrderTimeoutMessage(order.getId(), order.getVersion()), deliveryTime);
		log.info("创建订单 {}，商品 {} x{}，状态 {}，版本 {}，{} 后到期检查", view.id(), view.productCode(), view.quantity(),
				view.status(), view.version(), timeout);
		log.info("订单 {} 的取消消息将在 {} 投递", view.id(), deliveryTime.atZone(ZoneId.systemDefault()));
		return view;
	}

	public OrderView get(Long orderId) {
		Order order = this.required(orderId);
		synchronized (order) {
			return OrderView.from(order);
		}
	}

	public OrderView pay(Long orderId) {
		Order order = this.required(orderId);
		synchronized (order) {
			long previousVersion = order.getVersion();
			if (!order.pay()) {
				log.warn("订单 {} 支付失败，当前状态 {}", orderId, order.getStatus());
				throw new ResponseStatusException(HttpStatus.CONFLICT, "order " + orderId + " is " + order.getStatus());
			}
			log.info("订单 {} 支付成功，状态 {}，版本 {} -> {}，到期消息到达后不会取消", orderId, order.getStatus(), previousVersion,
					order.getVersion());
			return OrderView.from(order);
		}
	}

	public void cancelOnTimeout(OrderTimeoutMessage message) {
		this.orderRepository.findById(message.orderId()).ifPresentOrElse(order -> {
			synchronized (order) {
				log.info("核对订单 {}，消息版本 {}，当前状态 {}，当前版本 {}", order.getId(), message.orderVersion(), order.getStatus(),
						order.getVersion());
				if (order.cancelUnpaid(message.orderVersion())) {
					log.info("订单 {} 仍未支付，已取消", order.getId());
				}
				else {
					log.info("订单 {} 不取消，当前状态 {}，当前版本 {}，消息版本 {}", order.getId(), order.getStatus(), order.getVersion(),
							message.orderVersion());
				}
			}
		}, () -> log.warn("到期消息对应的订单 {} 不存在", message.orderId()));
	}

	private Order required(Long orderId) {
		return this.orderRepository.findById(orderId)
			.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "order " + orderId + " not found"));
	}

}
