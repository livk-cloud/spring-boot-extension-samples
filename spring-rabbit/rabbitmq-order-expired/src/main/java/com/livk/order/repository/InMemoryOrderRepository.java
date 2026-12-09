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

package com.livk.order.repository;

import com.livk.order.domain.Order;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * @author livk
 */
@Repository
public class InMemoryOrderRepository implements OrderRepository {

	private final AtomicLong ids = new AtomicLong();

	private final ConcurrentHashMap<Long, Order> orders = new ConcurrentHashMap<>();

	@Override
	public Order save(Order order) {
		long id = this.ids.incrementAndGet();
		order.assignId(id);
		this.orders.put(id, order);
		return order;
	}

	@Override
	public Optional<Order> findById(Long id) {
		if (id == null) {
			return Optional.empty();
		}
		return Optional.ofNullable(this.orders.get(id));
	}

}
