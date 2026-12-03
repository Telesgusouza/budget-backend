package com.example.demo.recurringBill;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.example.demo.exceptions.AuthenticationRequiredOrFailed;
import com.example.demo.exceptions.InvalidFieldException;
import com.example.demo.exceptions.ResourceNotFoundException;
import com.example.demo.user.User;
import com.example.demo.user.UserRepository;

import jakarta.transaction.Transactional;

@Service
public class RecurringBillService {

	@Autowired
	private RecurringBillRepository repo;

	@Autowired
	private UserRepository userRepository;

	public List<RecurringBill> searchRecurringBills(UUID userId, String name) {

		if (userId == null) {
			throw new InvalidFieldException("User ID cannot be null");
		}

		if (name == null || name.isBlank()) {
			throw new InvalidFieldException("Name cannot be null or empty");
		}

		try {
			return repo.findByUserIdAndNameContainingIgnoreCase(userId, name.trim());
		} catch (DataAccessException ex) {
			throw new ResourceNotFoundException("Unable to search recurring bills");
		}
	}

	public RecurringbillHomeDTO calcularTotais(User user) {

		if (user == null) {
			throw new AuthenticationRequiredOrFailed("User cannot be null.");
		}

		List<RecurringBill> bills = Optional.ofNullable(user.getRecurringBills()).orElse(Collections.emptyList());

		float total = 0f;
		float overdue = 0f;
		float notYetDue = 0f;

		LocalDate today = LocalDate.now();

		for (RecurringBill bill : bills) {

			if (bill == null) {
				continue;
			}

			if (bill.getValue() < 0) {
				continue;
			}

			float billValue = bill.getValue();

			total = total + billValue;

			LocalDate invoiceDueDate;

			try {
				invoiceDueDate = LocalDate.of(today.getYear(), today.getMonth(), bill.getDueDate());
			} catch (DateTimeException e) {
				continue;
			}

			boolean unpaid = bill.getLastBillPaid() == null
					|| bill.getLastBillPaid().isBefore(invoiceDueDate.atStartOfDay().toInstant(ZoneOffset.UTC));

			if (invoiceDueDate.isBefore(today)) {
				if (unpaid) {
					overdue = overdue + billValue;
				}
			} else {
				notYetDue = notYetDue + billValue;
			}
		}

		return new RecurringbillHomeDTO(total, notYetDue, overdue);
	}

	@Transactional
	public RecurringBill addNewRecurringBill(RecurringBillDTO data, User user) {

		if (data == null) {
			throw new InvalidFieldException("Recurring account details are mandatory.");
		}

		if (user == null) {
			throw new AuthenticationRequiredOrFailed("User is required.");
		}

		if (data.name() == null || data.name().trim().isEmpty()) {
			throw new InvalidFieldException("The name of the recurring bill is mandatory.");
		}

		if (data.value() <= 0) {
			throw new InvalidFieldException("The value must be greater than zero.");
		}

		if (data.dueDate() == null || data.dueDate() < 1 || data.dueDate() > 31) {

			throw new InvalidFieldException("Invalid due date.");
		}

		if (user.getRecurringBills() == null) {
			user.setRecurringBills(new ArrayList<>());
		}

		RecurringBill newRecurringBill = new RecurringBill(null, data.name().trim(), data.value(), data.dueDate(),
				null);

		newRecurringBill.setUser(user);

		RecurringBill saved = repo.save(newRecurringBill);

		user.getRecurringBills().add(saved);

		userRepository.save(user);

		return saved;
	}

	@Transactional
	public void editRecurringBill(RecurringBillDTO data, UUID id) {

		if (id == null) {
			throw new InvalidFieldException("ID is mandatory.");
		}

		if (data == null) {
			throw new InvalidFieldException("Account details are required.");
		}

		if (data.name() == null || data.name().isBlank()) {
			throw new InvalidFieldException("Name is required.");
		}

		if (data.value() <= 0) {
			throw new InvalidFieldException("The value must be greater than zero.");
		}

		if (data.dueDate() < 1 || data.dueDate() > 31) {
			throw new InvalidFieldException("Invalid due date.");
		}

		RecurringBill recurringBill = repo.findById(id)
				.orElseThrow(() -> new ResourceNotFoundException("Recurring Bill not found"));

		boolean changed = false;

		if (!Objects.equals(data.name(), recurringBill.getName())) {
			recurringBill.setName(data.name().trim());
			changed = true;
		}

		if (!Objects.equals(data.dueDate(), recurringBill.getDueDate())) {

			recurringBill.setDueDate(data.dueDate());
			changed = true;
		}

		if (!Objects.equals(data.value(), recurringBill.getValue())) {

			recurringBill.setValue(data.value());
			changed = true;
		}

		if (!changed) {
			throw new InvalidFieldException("There are no changes to be made.");
		}

		repo.save(recurringBill);
	}

	@Transactional
	public void deleteRecurringBills(UUID id) {

		if (id == null) {
			throw new InvalidFieldException("ID is mandatory.");
		}

		RecurringBill recurringBill = repo.findById(id)
				.orElseThrow(() -> new ResourceNotFoundException("Recurring Bill not found."));

		repo.delete(recurringBill);
	}

	public Page<RecurringBill> getRecurringBillsPageable(Pageable pageable) {

		if (pageable == null) {
			throw new InvalidFieldException("Pageable cannot be null.");
		}

		if (pageable.getPageSize() > 100) {
			throw new InvalidFieldException("The maximum page size is 100.");
		}

		return repo.findAll(pageable);
	}

}
