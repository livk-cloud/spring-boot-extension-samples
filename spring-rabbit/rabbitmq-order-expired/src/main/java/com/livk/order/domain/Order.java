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

package com.livk.order.domain;

import lombok.Getter;

/**
 * @author livk
 */
@Getter
public class Order {

	private Long id;

	private final String productCode;

	private final int quantity;

	private OrderStatus status;

	private long version;

	private Order(String productCode, int quantity) {
		this.productCode = productCode;
		this.quantity = quantity;
		this.status = OrderStatus.UNPAID;
	}

	public static Order create(CreateOrderCommand command) {
		return new Order(command.productCode(), command.quantity());
	}

	public void assignId(Long id) {
		this.id = id;
	}

	public boolean pay() {
		if (this.status != OrderStatus.UNPAID) {
			return false;
		}
		this.status = OrderStatus.PAID;
		this.version++;
		return true;
	}

	public boolean cancelUnpaid(Long expectedVersion) {
		if (this.status != OrderStatus.UNPAID || expectedVersion == null || this.version != expectedVersion) {
			return false;
		}
		this.status = OrderStatus.CANCELLED;
		this.version++;
		return true;
	}

}
