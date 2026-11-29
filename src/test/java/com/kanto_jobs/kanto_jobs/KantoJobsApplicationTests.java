package com.kanto_jobs.kanto_jobs;

import com.kanto_jobs.kanto_jobs.common.ManilaTime;
import com.kanto_jobs.kanto_jobs.domain.User;
import com.kanto_jobs.kanto_jobs.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class KantoJobsApplicationTests {

	@Autowired
	private UserRepository userRepository;

	@Test
	void contextLoads() {
	}

	@Test
	void adminGigCoinFilterReturnsOnlyPositiveBalancesInDescendingOrder() {
		Page<User> holders = userRepository.searchAllForAdmin(
			"",
			null,
			null,
			"ALL",
			true,
			false,
			false,
			ManilaTime.now(),
			false,
			ManilaTime.now(),
			PageRequest.of(0, 100, Sort.by(Sort.Order.desc("gigCoins")))
		);

		assertEquals(userRepository.countByGigCoinsGreaterThan(0), holders.getTotalElements());
		assertTrue(holders.getContent().stream().allMatch(user -> user.getGigCoins() != null && user.getGigCoins() > 0));
		for (int index = 1; index < holders.getContent().size(); index++) {
			assertTrue(holders.getContent().get(index - 1).getGigCoins() >= holders.getContent().get(index).getGigCoins());
		}

		Page<User> zeroBalanceUsers = userRepository.searchAllForAdmin(
			"",
			null,
			null,
			"ALL",
			false,
			true,
			false,
			ManilaTime.now(),
			false,
			ManilaTime.now(),
			PageRequest.of(0, 100)
		);

		assertEquals(userRepository.countUsersWithZeroGigCoins(), zeroBalanceUsers.getTotalElements());
		assertTrue(zeroBalanceUsers.getContent().stream().allMatch(user -> user.getGigCoins() == null || user.getGigCoins() == 0));
	}
}
