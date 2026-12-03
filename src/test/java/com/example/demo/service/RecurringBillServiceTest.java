package com.example.demo.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
//import static org.mockito.Mockito.mock;
//import static org.mockito.Mockito.times;
//import static org.mockito.Mockito.verify;
//import static org.mockito.Mockito.verifyNoInteractions;
//import static org.mockito.Mockito.when;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import com.example.demo.exceptions.AuthenticationRequiredOrFailed;
import com.example.demo.exceptions.InvalidFieldException;
import com.example.demo.exceptions.ResourceNotFoundException;
import com.example.demo.recurringBill.RecurringBill;
import com.example.demo.recurringBill.RecurringBillDTO;
import com.example.demo.recurringBill.RecurringBillRepository;
import com.example.demo.recurringBill.RecurringBillService;
import com.example.demo.recurringBill.RecurringbillHomeDTO;
import com.example.demo.user.User;
import com.example.demo.user.UserRepository;

@ExtendWith(MockitoExtension.class)
public class RecurringBillServiceTest {

	@Mock
	private RecurringBillRepository recurringBillRepository;

	@Mock
	private UserRepository userRepository;

	@InjectMocks
	private RecurringBillService recurringBillService;

	// searchRecurringBills
	@Test
	void shouldReturnRecurringBillsWhenSearchIsSuccessful() {
		String name = "Netflix";

		UUID userId = UUID.randomUUID();

		List<RecurringBill> expectedBills = List.of(mock(RecurringBill.class), mock(RecurringBill.class));

		when(this.recurringBillRepository.findByUserIdAndNameContainingIgnoreCase(userId, name))
				.thenReturn(expectedBills);

		List<RecurringBill> result = this.recurringBillService.searchRecurringBills(userId, name);

		assertNotNull(result);
		assertEquals(2, result.size());
		assertEquals(expectedBills, result);

		verify(this.recurringBillRepository, times(1)).findByUserIdAndNameContainingIgnoreCase(userId, name);
	}

	@Test
	void shouldReturnEmptyListWhenNoRecurringBillsAreFound() {
		String name = "Netflix";

		UUID userId = UUID.randomUUID();

		when(this.recurringBillRepository.findByUserIdAndNameContainingIgnoreCase(userId, name)).thenReturn(List.of());

		List<RecurringBill> result = this.recurringBillService.searchRecurringBills(userId, name);

		assertNotNull(result);
		assertTrue(result.isEmpty());

		verify(this.recurringBillRepository, times(1)).findByUserIdAndNameContainingIgnoreCase(userId, name);
	}

	@Test
	void shouldThrowInvalidFieldExceptionWhenUserIdIsNull() {
		InvalidFieldException exception = assertThrows(InvalidFieldException.class,
				() -> this.recurringBillService.searchRecurringBills(null, "Netflix"));

		assertEquals("Invalid field exception. Id User ID cannot be null", exception.getMessage());

		verifyNoInteractions(this.recurringBillRepository);
	}

	@Test
	void shouldThrowInvalidFieldExceptionWhenNameIsNull() {

		UUID userId = UUID.randomUUID();

		InvalidFieldException exception = assertThrows(InvalidFieldException.class,
				() -> this.recurringBillService.searchRecurringBills(userId, null));

		assertEquals("Invalid field exception. Id Name cannot be null or empty", exception.getMessage());

		verifyNoInteractions(this.recurringBillRepository);
	}

	@Test
	void shouldThrowInvalidFieldExceptionWhenNameIsEmpty() {

		UUID userId = UUID.randomUUID();

		InvalidFieldException exception = assertThrows(InvalidFieldException.class,
				() -> this.recurringBillService.searchRecurringBills(userId, ""));

		assertEquals("Invalid field exception. Id Name cannot be null or empty", exception.getMessage());

		verifyNoInteractions(this.recurringBillRepository);
	}

	@Test
	void shouldThrowInvalidFieldExceptionWhenNameIsBlank() {
		UUID userId = UUID.randomUUID();

		InvalidFieldException exception = assertThrows(InvalidFieldException.class,
				() -> this.recurringBillService.searchRecurringBills(userId, "   "));

		assertEquals("Invalid field exception. Id Name cannot be null or empty", exception.getMessage());

		verifyNoInteractions(this.recurringBillRepository);
	}

	@Test
	void shouldTrimNameBeforeSearching() {

		UUID userId = UUID.randomUUID();

		String name = "  Netflix  ";

		List<RecurringBill> expectedBills = List.of(mock(RecurringBill.class));

		when(this.recurringBillRepository.findByUserIdAndNameContainingIgnoreCase(userId, "Netflix"))
				.thenReturn(expectedBills);

		List<RecurringBill> result = this.recurringBillService.searchRecurringBills(userId, name);

		assertEquals(expectedBills, result);

		verify(this.recurringBillRepository, times(1)).findByUserIdAndNameContainingIgnoreCase(userId, "Netflix");
	}

	@Test
	void shouldThrowResourceNotFoundExceptionWhenRepositoryThrowsDataAccessException() {
		UUID userId = UUID.randomUUID();

		String name = "Netflix";

		when(this.recurringBillRepository.findByUserIdAndNameContainingIgnoreCase(userId, name))
				.thenThrow(new DataAccessException("Database error") {
				});

		ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
				() -> this.recurringBillService.searchRecurringBills(userId, name));

		assertEquals("Resource not found. Id Unable to search recurring bills", exception.getMessage());

		verify(this.recurringBillRepository, times(1)).findByUserIdAndNameContainingIgnoreCase(userId, name);
	}

	// calcularTotais
	@Test
	void shouldCalculateTotalsSuccessfully() {

		LocalDate today = LocalDate.now();

		User user = mock(User.class);

		RecurringBill overdueBill = mock(RecurringBill.class);
		when(overdueBill.getValue()).thenReturn(100f);
		when(overdueBill.getDueDate()).thenReturn(today.minusDays(1).getDayOfMonth());
		when(overdueBill.getLastBillPaid()).thenReturn(null);

		RecurringBill futureBill = mock(RecurringBill.class);
		when(futureBill.getValue()).thenReturn(200f);
		when(futureBill.getDueDate()).thenReturn(today.plusDays(1).getDayOfMonth());
		when(futureBill.getLastBillPaid()).thenReturn(null);

		when(user.getRecurringBills()).thenReturn(List.of(overdueBill, futureBill));

		RecurringbillHomeDTO result = recurringBillService.calcularTotais(user);

		assertEquals(300f, result.total());
		assertEquals(200f, result.notYetDue());
		assertEquals(100f, result.Overdue());
	}

	@Test
	void mustThrowExceptionWhenUserForNull() {

		AuthenticationRequiredOrFailed exception = assertThrows(AuthenticationRequiredOrFailed.class,
				() -> recurringBillService.calcularTotais(null));

		assertEquals("Authentication required or failed. ID User cannot be null.", exception.getMessage());
	}

	@Test
	void shouldIgnoreBillsWithNegativeValue() {

		RecurringBill bill = mock(RecurringBill.class);

		User user = mock(User.class);

		when(bill.getValue()).thenReturn(-100f);

		when(user.getRecurringBills()).thenReturn(List.of(bill));

		RecurringbillHomeDTO result = recurringBillService.calcularTotais(user);

		assertEquals(0f, result.total());
		assertEquals(0f, result.Overdue());
		assertEquals(0f, result.notYetDue());
	}

	@Test
	void shouldIgnoreNullBill() {

		User user = mock(User.class);

		List<RecurringBill> list = null;

		when(user.getRecurringBills()).thenReturn(list);

		RecurringbillHomeDTO result = recurringBillService.calcularTotais(user);

		assertEquals(0f, result.total());
		assertEquals(0f, result.Overdue());
		assertEquals(0f, result.notYetDue());
	}

	@Test
	void mustReturnZerosWhenListForNull() {

		User user = mock(User.class);

		when(user.getRecurringBills()).thenReturn(null);

		RecurringbillHomeDTO result = this.recurringBillService.calcularTotais(user);

		assertEquals(0f, result.total());
		assertEquals(0f, result.Overdue());
		assertEquals(0f, result.notYetDue());
	}

	@Test
	void noDeveSumOverdueWhenContaJaWasPaid() {

		User user = mock(User.class);
		LocalDate today = LocalDate.now();

		RecurringBill bill = mock(RecurringBill.class);

		when(bill.getValue()).thenReturn(100f);
		when(bill.getDueDate()).thenReturn(today.minusDays(1).getDayOfMonth());

		LocalDate dueDate = LocalDate.of(today.getYear(), today.getMonth(), today.minusDays(1).getDayOfMonth());

		when(bill.getLastBillPaid()).thenReturn(dueDate.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC));

		when(user.getRecurringBills()).thenReturn(List.of(bill));

		RecurringbillHomeDTO result = this.recurringBillService.calcularTotais(user);

		assertEquals(100f, result.total());
		assertEquals(0f, result.Overdue());
	}

	@Test
	void shouldIgnoreInvalidDueDate() {

		RecurringBill bill = mock(RecurringBill.class);

		User user = mock(User.class);

		when(bill.getValue()).thenReturn(100f);
		when(bill.getDueDate()).thenReturn(32);

		when(user.getRecurringBills()).thenReturn(List.of(bill));

		RecurringbillHomeDTO result = this.recurringBillService.calcularTotais(user);

		assertEquals(100f, result.total());
		assertEquals(0f, result.Overdue());
		assertEquals(0f, result.notYetDue());
	}

	// addNewRecurringBill
	@Test
	void shouldThrowExceptionWhenDataIsNull() {

		User user = mock(User.class);

		InvalidFieldException exception = assertThrows(InvalidFieldException.class,
				() -> recurringBillService.addNewRecurringBill(null, user));

		assertEquals("Invalid field exception. Id Recurring account details are mandatory.", exception.getMessage());
	}

	@Test
	void shouldThrowExceptionWhenUserIsNull() {

		RecurringBillDTO dto = new RecurringBillDTO("Internet", 10, 100f);

		AuthenticationRequiredOrFailed exception = assertThrows(AuthenticationRequiredOrFailed.class,
				() -> recurringBillService.addNewRecurringBill(dto, null));

		assertEquals("Authentication required or failed. ID User is required.", exception.getMessage());
	}

	@Test
	void shouldThrowExceptionWhenNameIsNull() {

		User user = mock(User.class);

		RecurringBillDTO dto = new RecurringBillDTO(null, 10, 100f);

		InvalidFieldException exception = assertThrows(InvalidFieldException.class,
				() -> recurringBillService.addNewRecurringBill(dto, user));

		assertEquals("Invalid field exception. Id The name of the recurring bill is mandatory.",
				exception.getMessage());
	}

	@Test
	void shouldThrowExceptionWhenNameIsBlank() {

		User user = mock(User.class);

		RecurringBillDTO dto = new RecurringBillDTO("   ", 10, 100f);

		InvalidFieldException exception = assertThrows(InvalidFieldException.class,
				() -> recurringBillService.addNewRecurringBill(dto, user));

		assertEquals("Invalid field exception. Id The name of the recurring bill is mandatory.",
				exception.getMessage());
	}

	@Test
	void shouldThrowExceptionWhenValueIsZero() {

		User user = mock(User.class);

		RecurringBillDTO dto = new RecurringBillDTO("Internet", 0, 0f);

		InvalidFieldException exception = assertThrows(InvalidFieldException.class,
				() -> recurringBillService.addNewRecurringBill(dto, user));

		assertEquals("Invalid field exception. Id The value must be greater than zero.", exception.getMessage());
	}

	@Test
	void shouldThrowExceptionWhenValueIsNegative() {

		User user = mock(User.class);

		RecurringBillDTO dto = new RecurringBillDTO("Internet", 0, -10f);

		InvalidFieldException exception = assertThrows(InvalidFieldException.class,
				() -> recurringBillService.addNewRecurringBill(dto, user));

		assertEquals("Invalid field exception. Id The value must be greater than zero.", exception.getMessage());
	}

	@Test
	void shouldThrowExceptionWhenDueDateIsLessThanOne() {

		User user = mock(User.class);

		RecurringBillDTO dto = new RecurringBillDTO("Internet", 0, 100f);

		InvalidFieldException exception = assertThrows(InvalidFieldException.class,
				() -> recurringBillService.addNewRecurringBill(dto, user));

		assertEquals("Invalid field exception. Id Invalid due date.", exception.getMessage());
	}

	@Test
	void shouldThrowExceptionWhenDueDateIsGreaterThan31() {

		User user = mock(User.class);

		RecurringBillDTO dto = new RecurringBillDTO("Internet", 32, 32f);

		InvalidFieldException exception = assertThrows(InvalidFieldException.class,
				() -> recurringBillService.addNewRecurringBill(dto, user));

		assertEquals("Invalid field exception. Id Invalid due date.", exception.getMessage());
	}

	@Test
	void shouldAddRecurringBillSuccessfully() {

		User user = mock(User.class);

		List<RecurringBill> bills = new ArrayList<>();

		when(user.getRecurringBills()).thenReturn(bills);

		RecurringBillDTO dto = new RecurringBillDTO("Internet", 10, 120f);

		RecurringBill savedBill = new RecurringBill(UUID.randomUUID(), "Internet", 120f, 10, null);

		when(this.recurringBillRepository.save(any(RecurringBill.class))).thenReturn(savedBill);

		RecurringBill result = recurringBillService.addNewRecurringBill(dto, user);

		assertNotNull(result);
		assertEquals("Internet", result.getName());

		verify(this.recurringBillRepository).save(any(RecurringBill.class));
		verify(userRepository).save(user);

		assertEquals(1, bills.size());
		assertEquals(savedBill, bills.get(0));
	}

	@Test
	void shouldInitializeRecurringBillsWhenNull() {

		User user = new User();
		user.setRecurringBills(null);

		RecurringBillDTO dto = new RecurringBillDTO("Internet", 10, 120f);

		RecurringBill savedBill = new RecurringBill(UUID.randomUUID(), "Internet", 120f, 10, null);

		when(recurringBillRepository.save(any(RecurringBill.class))).thenReturn(savedBill);

		recurringBillService.addNewRecurringBill(dto, user);

		assertNotNull(user.getRecurringBills());
		assertEquals(1, user.getRecurringBills().size());

		verify(userRepository).save(user);
	}

	// editRecurringBill
	@Test
	void shouldThrowExceptionWhenIdIsNull() {

		RecurringBillDTO dto = new RecurringBillDTO("Internet", 10, 100f);

		InvalidFieldException exception = assertThrows(InvalidFieldException.class,
				() -> recurringBillService.editRecurringBill(dto, null));

		assertEquals("Invalid field exception. Id ID is mandatory.", exception.getMessage());
	}

	@Test
	void mustThrowExcecaoWhenTheDataForemNullsFromEdit() {

		UUID id = UUID.randomUUID();

		InvalidFieldException exception = assertThrows(InvalidFieldException.class,
				() -> recurringBillService.editRecurringBill(null, id));

		assertEquals("Invalid field exception. Id Account details are required.", exception.getMessage());
	}

	@Test
	void shouldThrowExceptionWhenNameIsNullFromEdit() {

		UUID id = UUID.randomUUID();

		RecurringBillDTO dto = new RecurringBillDTO(null, 10, 100f);

		InvalidFieldException exception = assertThrows(InvalidFieldException.class,
				() -> recurringBillService.editRecurringBill(dto, id));

		assertEquals("Invalid field exception. Id Name is required.", exception.getMessage());
	}

	@Test
	void shouldThrowExceptionWhenNameIsBlankFromEdit() {

		UUID id = UUID.randomUUID();

		RecurringBillDTO dto = new RecurringBillDTO("   ", 10, 100f);

		InvalidFieldException exception = assertThrows(InvalidFieldException.class,
				() -> recurringBillService.editRecurringBill(dto, id));

		assertEquals("Invalid field exception. Id Name is required.", exception.getMessage());
	}

	@Test
	void shouldThrowExceptionWhenValueIsInvalid() {

		UUID id = UUID.randomUUID();

		RecurringBillDTO dto = new RecurringBillDTO("Internet", 10, 0f);

		InvalidFieldException exception = assertThrows(InvalidFieldException.class,
				() -> recurringBillService.editRecurringBill(dto, id));

		assertEquals("Invalid field exception. Id The value must be greater than zero.", exception.getMessage());
	}

	@Test
	void shouldThrowExceptionWhenDueDateIsLessThanOneFromEdit() {

		UUID id = UUID.randomUUID();

		RecurringBillDTO dto = new RecurringBillDTO("Internet", 0, 100f);

		InvalidFieldException exception = assertThrows(InvalidFieldException.class,
				() -> recurringBillService.editRecurringBill(dto, id));

		assertEquals("Invalid field exception. Id Invalid due date.", exception.getMessage());
	}

	@Test
	void shouldThrowExceptionWhenDueDateIsGreaterThan31FromEdit() {

		UUID id = UUID.randomUUID();

		RecurringBillDTO dto = new RecurringBillDTO("Internet", 32, 100f);

		InvalidFieldException exception = assertThrows(InvalidFieldException.class,
				() -> recurringBillService.editRecurringBill(dto, id));

		assertEquals("Invalid field exception. Id Invalid due date.", exception.getMessage());
	}

	@Test
	void shouldThrowExceptionWhenRecurringBillDoesNotExist() {

		UUID id = UUID.randomUUID();

		RecurringBillDTO dto = new RecurringBillDTO("Internet", 10, 100f);

		when(recurringBillRepository.findById(id)).thenReturn(Optional.empty());

		ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
				() -> recurringBillService.editRecurringBill(dto, id));

		assertEquals("Resource not found. Id Recurring Bill not found", exception.getMessage());
	}

	@Test
	void shouldThrowExceptionWhenNothingChanges() {

		UUID id = UUID.randomUUID();

		RecurringBill recurringBill = new RecurringBill(id, "Internet", 100f, 10, null);

		RecurringBillDTO dto = new RecurringBillDTO("Internet", 10, 100f);

		when(recurringBillRepository.findById(id)).thenReturn(Optional.of(recurringBill));

		InvalidFieldException exception = assertThrows(InvalidFieldException.class,
				() -> recurringBillService.editRecurringBill(dto, id));

		assertEquals("Invalid field exception. Id There are no changes to be made.", exception.getMessage());

		verify(recurringBillRepository, never()).save(any());
	}

	@Test
	void shouldUpdateName() {

		UUID id = UUID.randomUUID();

		RecurringBill recurringBill = new RecurringBill(id, "Internet", 100f, 10, null);

		RecurringBillDTO dto = new RecurringBillDTO("Internet Fibra", 10, 100f);

		when(recurringBillRepository.findById(id)).thenReturn(Optional.of(recurringBill));

		recurringBillService.editRecurringBill(dto, id);

		assertEquals("Internet Fibra", recurringBill.getName());

		verify(recurringBillRepository).save(recurringBill);
	}

	// deleteRecurringBills
	@Test
	void shouldThrowExceptionWhenIdIsNullFromDelete() {

		InvalidFieldException exception = assertThrows(InvalidFieldException.class,
				() -> recurringBillService.deleteRecurringBills(null));

		assertEquals("Invalid field exception. Id ID is mandatory.", exception.getMessage());

		verify(recurringBillRepository, never()).findById(any());

		verify(recurringBillRepository, never()).delete(any());
	}

	@Test
	void shouldThrowExceptionWhenRecurringBillNotFound() {

		UUID id = UUID.randomUUID();

		when(recurringBillRepository.findById(id)).thenReturn(Optional.empty());

		ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
				() -> recurringBillService.deleteRecurringBills(id));

		assertEquals("Resource not found. Id Recurring Bill not found.", exception.getMessage());

		verify(recurringBillRepository).findById(id);

		verify(recurringBillRepository, never()).delete(any());
	}

	@Test
	void shouldDeleteRecurringBillSuccessfully() {

		UUID id = UUID.randomUUID();

		RecurringBill recurringBill = new RecurringBill(id, "Internet", 100f, 10, null);

		when(recurringBillRepository.findById(id)).thenReturn(Optional.of(recurringBill));

		recurringBillService.deleteRecurringBills(id);

		verify(recurringBillRepository).findById(id);

		verify(recurringBillRepository).delete(recurringBill);
	}

	@Test
	void shouldDeleteTheCorrectRecurringBill() {

		UUID id = UUID.randomUUID();

		RecurringBill recurringBill = new RecurringBill(id, "Netflix", 59.90f, 15, null);

		when(recurringBillRepository.findById(id)).thenReturn(Optional.of(recurringBill));

		recurringBillService.deleteRecurringBills(id);

		ArgumentCaptor<RecurringBill> captor = ArgumentCaptor.forClass(RecurringBill.class);

		verify(recurringBillRepository).delete(captor.capture());

		assertEquals(id, captor.getValue().getId());
	}
	
	// getRecurringBillsPageable
	@Test
	void shouldThrowExceptionWhenPageableIsNull() {

	    InvalidFieldException exception =
	            assertThrows(
	                    InvalidFieldException.class,
	                    () -> recurringBillService.getRecurringBillsPageable(null)
	            );

	    assertEquals(
	            "Invalid field exception. Id Pageable cannot be null.",
	            exception.getMessage()
	    );

	    verify(recurringBillRepository, never())
	            .findAll(any(Pageable.class));
	}
	
	@Test
	void shouldThrowExceptionWhenPageSizeIsGreaterThan100() {

	    Pageable pageable =
	            PageRequest.of(0, 101);

	    InvalidFieldException exception =
	            assertThrows(
	                    InvalidFieldException.class,
	                    () -> recurringBillService.getRecurringBillsPageable(
	                            pageable
	                    )
	            );

	    assertEquals(
	            "Invalid field exception. Id The maximum page size is 100.",
	            exception.getMessage()
	    );

	    verify(recurringBillRepository, never())
	            .findAll(any(Pageable.class));
	}
	
	@Test
	void shouldReturnRecurringBillsPage() {

	    Pageable pageable =
	            PageRequest.of(0, 10);

	    List<RecurringBill> bills = List.of(
	            new RecurringBill(
	                    UUID.randomUUID(),
	                    "Internet",
	                    120f,
	                    10,
	                    null
	            ),
	            new RecurringBill(
	                    UUID.randomUUID(),
	                    "Netflix",
	                    59.90f,
	                    15,
	                    null
	            )
	    );

	    Page<RecurringBill> expectedPage =
	            new PageImpl<>(bills, pageable, bills.size());

	    when(recurringBillRepository.findAll(pageable))
	            .thenReturn(expectedPage);

	    Page<RecurringBill> result =
	            recurringBillService.getRecurringBillsPageable(
	                    pageable
	            );

	    assertNotNull(result);
	    assertEquals(2, result.getTotalElements());
	    assertEquals(2, result.getContent().size());

	    verify(recurringBillRepository)
	            .findAll(pageable);
	}

}


/*
  
  	public Page<RecurringBill> getRecurringBillsPageable(Pageable pageable) {

		return this.repo.findAll(pageable);
	}
 
 */


































