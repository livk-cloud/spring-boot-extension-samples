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

package com.livk.order.listener;

import com.livk.order.config.OrderRabbitConfig;
import com.livk.order.message.OrderTimeoutMessage;
import com.livk.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * @author livk
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderTimeoutListener {

	private final OrderService orderService;

	@RabbitListener(queues = OrderRabbitConfig.ORDER_CANCEL_QUEUE)
	public void onOrderTimeout(OrderTimeoutMessage message) {
		log.info("队列 {} 投递到期消息，订单 {}，消息版本 {}", OrderRabbitConfig.ORDER_CANCEL_QUEUE, message.orderId(),
				message.orderVersion());
		this.orderService.cancelOnTimeout(message);
	}

}
