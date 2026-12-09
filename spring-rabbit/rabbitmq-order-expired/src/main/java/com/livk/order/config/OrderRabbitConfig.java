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

package com.livk.order.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

/**
 * 取消消息直接进入 Quorum Queue，由 x-opt-delivery-time 决定何时可消费。
 *
 * @author livk
 */
@Configuration
@EnableConfigurationProperties(OrderProperties.class)
public class OrderRabbitConfig {

	public static final String ORDER_EXCHANGE = "order.exchange";

	public static final String ORDER_CANCEL_QUEUE = "order.cancel.queue";

	public static final String ORDER_CANCEL_ROUTING_KEY = "order.cancel";

	@Bean
	public DirectExchange orderExchange() {
		return new DirectExchange(ORDER_EXCHANGE, true, false);
	}

	@Bean
	public Queue orderCancelQueue() {
		return QueueBuilder.durable(ORDER_CANCEL_QUEUE).quorum().build();
	}

	@Bean
	public Binding orderCancelBinding(Queue orderCancelQueue, DirectExchange orderExchange) {
		return BindingBuilder.bind(orderCancelQueue).to(orderExchange).with(ORDER_CANCEL_ROUTING_KEY);
	}

	@Bean
	public MessageConverter messageConverter(JsonMapper jsonMapper) {
		return new JacksonJsonMessageConverter(jsonMapper, "com.livk.order.message");
	}

}
