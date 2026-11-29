package com.kanto_jobs.kanto_jobs;

import com.kanto_jobs.kanto_jobs.common.ManilaTime;
import com.kanto_jobs.kanto_jobs.domain.Role;
import com.kanto_jobs.kanto_jobs.domain.User;
import com.kanto_jobs.kanto_jobs.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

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
			false,
			Role.USER,
			false,
			true,
			"ALL",
			true,
			false,
			false,
			ManilaTime.now(),
			false,
			ManilaTime.now(),
			false,
			"000000.000000",
			false,
			"000000.000000",
			false,
			PageRequest.of(0, 100, Sort.by(Sort.Order.desc("gigCoins")))
		);

		assertEquals(userRepository.countByGigCoinsGreaterThan(0), holders.getTotalElements());
		assertTrue(holders.getContent().stream().allMatch(user -> user.getGigCoins() != null && user.getGigCoins() > 0));
		for (int index = 1; index < holders.getContent().size(); index++) {
			assertTrue(holders.getContent().get(index - 1).getGigCoins() >= holders.getContent().get(index).getGigCoins());
		}

		Page<User> zeroBalanceUsers = userRepository.searchAllForAdmin(
			"",
			false,
			Role.USER,
			false,
			true,
			"ALL",
			false,
			true,
			false,
			ManilaTime.now(),
			false,
			ManilaTime.now(),
			false,
			"000000.000000",
			false,
			"000000.000000",
			false,
			PageRequest.of(0, 100)
		);

		assertEquals(userRepository.countUsersWithZeroGigCoins(), zeroBalanceUsers.getTotalElements());
		assertTrue(zeroBalanceUsers.getContent().stream().allMatch(user -> user.getGigCoins() == null || user.getGigCoins() == 0));
	}

	@Test
	@Transactional
	void nearbyGigsterSearchSupportsAnyAndSpecificLocations() {
		String suffix = UUID.randomUUID().toString();
		User anupulGigster = userRepository.save(User.builder()
			.email("nearby-anupul-" + suffix + "@test.invalid")
			.password("test")
			.firstName("Anupul")
			.lastName("Gigster")
			.barangay("Anupul")
			.city("Bamban, Tarlac")
			.build());
		User sanNicolasGigster = userRepository.save(User.builder()
			.email("nearby-san-nicolas-" + suffix + "@test.invalid")
			.password("test")
			.firstName("San Nicolas")
			.lastName("Gigster")
			.barangay("San Nicolas")
			.city("Bamban, Tarlac")
			.build());

		var allLocations = userRepository.findNearbyByBarangayAndCity("", "", -1L, true);
		var anupulOnly = userRepository.findNearbyByBarangayAndCity("Anupul", "Bamban, Tarlac", -1L, false);

		assertTrue(allLocations.stream().anyMatch(user -> user.getId().equals(anupulGigster.getId())));
		assertTrue(allLocations.stream().anyMatch(user -> user.getId().equals(sanNicolasGigster.getId())));
		assertTrue(anupulOnly.stream().anyMatch(user -> user.getId().equals(anupulGigster.getId())));
		assertTrue(anupulOnly.stream().noneMatch(user -> user.getId().equals(sanNicolasGigster.getId())));
	}
}
