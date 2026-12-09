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

package com.livk.order.message;

import com.livk.order.config.OrderRabbitConfig;
import com.rabbitmq.client.amqp.Publisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbitmq.client.RabbitAmqpTemplate;
import org.springframework.amqp.rabbitmq.client.RabbitAmqpUtils;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.ZoneId;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * @author livk
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderTimeoutPublisher {

	private final RabbitAmqpTemplate rabbitAmqpTemplate;

	private final MessageConverter messageConverter;

	public void publish(OrderTimeoutMessage payload, Instant deliveryTime) {
		MessageProperties properties = new MessageProperties();
		properties.setDeliveryMode(MessageDeliveryMode.PERSISTENT);
		Message message = this.messageConverter.toMessage(payload, properties);

		Publisher publisher = this.rabbitAmqpTemplate.getPublisher();
		com.rabbitmq.client.amqp.Message amqpMessage = publisher.message()
			.toAddress()
			.exchange(OrderRabbitConfig.ORDER_EXCHANGE)
			.key(OrderRabbitConfig.ORDER_CANCEL_ROUTING_KEY)
			.message();
		RabbitAmqpUtils.toAmqpMessage(message, amqpMessage);
		// AMQP 1.0 上这是 message annotation，写成 header 不会延迟。
		amqpMessage.annotation(MessageProperties.DELIVERY_TIME, deliveryTime.toEpochMilli());

		CompletableFuture<Boolean> published = new CompletableFuture<>();
		publisher.publish(amqpMessage, context -> {
			switch (context.status()) {
				case ACCEPTED -> published.complete(true);
				case REJECTED -> {
					log.error("订单 {} 的取消消息被 Broker 拒绝，原因 {}", payload.orderId(), context.failureCause().getMessage());
					published.completeExceptionally(
							new IllegalStateException("order timeout message was rejected: " + context.failureCause()));
				}
				case RELEASED -> {
					log.error("订单 {} 的取消消息被 Broker 退回", payload.orderId());
					published.completeExceptionally(new IllegalStateException("order timeout message was released"));
				}
			}
		});
		published.orTimeout(10, TimeUnit.SECONDS).join();
		log.info("订单 {} 版本 {} 的取消消息已写入 Quorum 队列 {}，投递时间 {}", payload.orderId(), payload.orderVersion(),
				OrderRabbitConfig.ORDER_CANCEL_QUEUE, deliveryTime.atZone(ZoneId.systemDefault()));
	}

}
