package com.example.demo.transaction;

import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.example.demo.budget.CategoryEnum;
import com.example.demo.user.User;

public interface TransactionRepository extends JpaRepository<Transaction, UUID> {

	List<Transaction> findByUserIdAndCategory(UUID userId, CategoryEnum category);
	Page<Transaction> findByUser(User user, Pageable pageable);
	Transaction findByIdAndUserId(UUID id, UUID userId);
}
