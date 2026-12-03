package com.example.demo.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayOutputStream;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import com.example.demo.budget.CategoryEnum;
import com.example.demo.exceptions.AuthenticationRequiredOrFailed;
import com.example.demo.exceptions.DatabaseException;
import com.example.demo.exceptions.InvalidFieldException;
import com.example.demo.exceptions.ResourceNotFoundException;
import com.example.demo.transaction.Transaction;
import com.example.demo.transaction.TransactionDTO;
import com.example.demo.transaction.TransactionRepository;
import com.example.demo.transaction.TransactionService;
import com.example.demo.transaction.TransactionsResponseHomeDTO;
import com.example.demo.transaction.otherPaymentReceiptDetailsDTO;
import com.example.demo.user.User;
import com.example.demo.user.UserRepository;

@ExtendWith(MockitoExtension.class)
public class TransactionServiceTest {

	@Mock
	private TransactionRepository transactionRepository;

	@Mock
	private UserRepository userRepository;

	@InjectMocks
	private TransactionService transactionService;

	@Test
	void shouldThrowExceptionWhenFileIsNull() {

		User user = new User();

		otherPaymentReceiptDetailsDTO dto = mock(otherPaymentReceiptDetailsDTO.class);

		assertThrows(InvalidFieldException.class, () -> transactionService.extract(null, dto, user));
	}

	@Test
	void shouldThrowExceptionWhenFileIsEmpty() {

		MultipartFile file = new MockMultipartFile("file", "receipt.pdf", "application/pdf", new byte[0]);

		User user = new User();

		otherPaymentReceiptDetailsDTO dto = mock(otherPaymentReceiptDetailsDTO.class);

		assertThrows(InvalidFieldException.class, () -> transactionService.extract(file, dto, user));
	}

	@Test
	void shouldThrowExceptionWhenUserIsNull() {

		MultipartFile file = new MockMultipartFile("file", "receipt.pdf", "application/pdf", "test".getBytes());

		otherPaymentReceiptDetailsDTO dto = mock(otherPaymentReceiptDetailsDTO.class);

		assertThrows(AuthenticationRequiredOrFailed.class, () -> transactionService.extract(file, dto, null));
	}

	@Test
	void shouldThrowExceptionWhenPdfReceiptIsUnknown() throws Exception {

		ByteArrayOutputStream output = new ByteArrayOutputStream();

		try (PDDocument document = new PDDocument()) {
			document.addPage(new PDPage());
			document.save(output);
		}

		MultipartFile file = new MockMultipartFile("file", "test.pdf", "application/pdf", output.toByteArray());

		User user = new User();

		otherPaymentReceiptDetailsDTO dto = mock(otherPaymentReceiptDetailsDTO.class);

		assertThrows(ResourceNotFoundException.class, () -> transactionService.extract(file, dto, user));
	}

	@Test
	void shouldThrowExceptionWhenImageIsInvalid() {

		MultipartFile file = new MockMultipartFile("file", "test.png", "image/png", "abc".getBytes());

		User user = new User();

		otherPaymentReceiptDetailsDTO dto = mock(otherPaymentReceiptDetailsDTO.class);

		assertThrows(ResourceNotFoundException.class, () -> transactionService.extract(file, dto, user));
	}

	// getTransactionsPageable
	@Test
	void shouldThrowExceptionWhenPageableIsNull() {

		User user = new User();

		InvalidFieldException exception = assertThrows(InvalidFieldException.class,
				() -> transactionService.getTransactionsPageable(null, user));

		assertEquals("Invalid field exception. Id Pageable cannot be null", exception.getMessage());

		verify(transactionRepository, never()).findByUser(any(), any());
	}

	@Test
	void shouldReturnTransactionsPageSuccessfully() {

		User user = new User();

		Pageable pageable = PageRequest.of(0, 10);

		List<Transaction> transactions = List.of(new Transaction(), new Transaction());

		Page<Transaction> expectedPage = new PageImpl<>(transactions, pageable, transactions.size());

		when(transactionRepository.findByUser(user, pageable)).thenReturn(expectedPage);

		Page<Transaction> result = transactionService.getTransactionsPageable(pageable, user);

		assertNotNull(result);

		assertEquals(2, result.getContent().size());

		assertEquals(2, result.getTotalElements());

		verify(transactionRepository).findByUser(user, pageable);
	}

	@Test
	void shouldThrowResourceNotFoundExceptionWhenRepositoryFails() {

		User user = new User();

		Pageable pageable = PageRequest.of(0, 10);

		when(transactionRepository.findByUser(user, pageable))
				.thenThrow(new DataAccessResourceFailureException("Database error"));

		ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
				() -> transactionService.getTransactionsPageable(pageable, user));

		assertTrue(exception.getMessage().contains("Error retrieving transactions"));

		verify(transactionRepository).findByUser(user, pageable);
	}

	// getForHomeTransactions
	@Test
	void getForHomeTransactionsShouldThrowExceptionWhenUserIsNull() {

		AuthenticationRequiredOrFailed exception = assertThrows(AuthenticationRequiredOrFailed.class,
				() -> transactionService.getForHomeTransactions(null));

		assertEquals("Authentication required or failed. ID User not specified", exception.getMessage());
	}

	@Test
	void shouldReturnEmptyListWhenTransactionsIsNull() {

		User user = mock(User.class);

		when(user.getTransactions()).thenReturn(null);

		List<TransactionsResponseHomeDTO> result = transactionService.getForHomeTransactions(user);

		assertNotNull(result);
		assertTrue(result.isEmpty());
	}

	@Test
	void shouldReturnEmptyListWhenTransactionsIsEmpty() {

		User user = mock(User.class);

		when(user.getTransactions()).thenReturn(Collections.emptyList());

		List<TransactionsResponseHomeDTO> result = transactionService.getForHomeTransactions(user);

		assertNotNull(result);
		assertTrue(result.isEmpty());
	}

	@Test
	void shouldReturnAllTransactionsWhenLessThanSix() {

		UUID id = UUID.randomUUID();

		Transaction transaction = new Transaction(id, "Pix Mercado", 50f, false, Instant.now(),
				CategoryEnum.DINING_OUT);

		User user = mock(User.class);

		when(user.getTransactions()).thenReturn(List.of(transaction));

		List<TransactionsResponseHomeDTO> result = transactionService.getForHomeTransactions(user);

		assertEquals(1, result.size());

		assertEquals(id, result.get(0).id());
		assertEquals("Pix Mercado", result.get(0).name());
	}

	@Test
	void shouldReturnOnlySixTransactions() {

		List<Transaction> transactions = new ArrayList<>();

		for (int i = 0; i < 10; i++) {

			transactions.add(new Transaction(UUID.randomUUID(), "Transaction " + i, 10f, false, Instant.now(),
					CategoryEnum.DINING_OUT));
		}

		User user = mock(User.class);

		when(user.getTransactions()).thenReturn(transactions);

		List<TransactionsResponseHomeDTO> result = transactionService.getForHomeTransactions(user);

		assertEquals(6, result.size());
	}

	@Test
	void shouldIgnoreNullTransactions() {

		Transaction transaction = new Transaction(UUID.randomUUID(), "Netflix", 59.90f, false, Instant.now(),
				CategoryEnum.DINING_OUT);

		List<Transaction> transactions = Arrays.asList(transaction, null);

		User user = mock(User.class);

		when(user.getTransactions()).thenReturn(transactions);

		List<TransactionsResponseHomeDTO> result = transactionService.getForHomeTransactions(user);

		assertEquals(1, result.size());

		assertEquals("Netflix", result.get(0).name());
	}

	@Test
	void shouldMapTransactionToResponseDTO() {

		UUID id = UUID.randomUUID();

		Instant date = Instant.now();

		Transaction transaction = new Transaction(id, "Internet", 120f, false, date, CategoryEnum.DINING_OUT);

		User user = mock(User.class);

		when(user.getTransactions()).thenReturn(List.of(transaction));

		List<TransactionsResponseHomeDTO> result = transactionService.getForHomeTransactions(user);

		TransactionsResponseHomeDTO dto = result.get(0);

		assertEquals(id, dto.id());
		assertEquals("Internet", dto.name());
		assertEquals(120f, dto.amount());
		assertEquals(date, dto.date());
		assertEquals(false, dto.statusAmount());
	}

	// addNewTransaction
	@Test
	void shouldThrowExceptionWhenDataIsNull() {

		User user = new User();

		InvalidFieldException exception = assertThrows(InvalidFieldException.class,
				() -> transactionService.addNewTransaction(null, user));

		assertEquals("Invalid field exception. Id Transaction details not provided", exception.getMessage());
	}

	@Test
	void addNewTransactionShouldThrowExceptionWhenUserIsNull() {

		TransactionDTO dto = new TransactionDTO("Pix", CategoryEnum.BILLS, 100f, false);

		AuthenticationRequiredOrFailed exception = assertThrows(AuthenticationRequiredOrFailed.class,
				() -> transactionService.addNewTransaction(dto, null));

		assertEquals("Authentication required or failed. ID User not specified", exception.getMessage());
	}

	@Test
	void shouldThrowExceptionWhenNameIsNull() {

		User user = new User();

		TransactionDTO dto = new TransactionDTO(null, CategoryEnum.BILLS, 100f, false);

		InvalidFieldException exception = assertThrows(InvalidFieldException.class,
				() -> transactionService.addNewTransaction(dto, user));

		assertEquals("Invalid field exception. Id Transaction name is required", exception.getMessage());
	}

	@Test
	void shouldThrowExceptionWhenNameIsBlank() {

		User user = new User();

		TransactionDTO dto = new TransactionDTO("   ", CategoryEnum.BILLS, 100f, false);

		InvalidFieldException exception = assertThrows(InvalidFieldException.class,
				() -> transactionService.addNewTransaction(dto, user));

		assertEquals("Invalid field exception. Id Transaction name is required", exception.getMessage());
	}

	@Test
	void shouldAddNewTransactionSuccessfully() {

		User user = new User();
		user.setTransactions(new ArrayList<>());

		TransactionDTO dto = new TransactionDTO("Pix Mercado", CategoryEnum.BILLS, 100f, false);

		Transaction savedTransaction = new Transaction(UUID.randomUUID(), "Pix Mercado", 150f, false, Instant.now(),
				CategoryEnum.BILLS);

		when(transactionRepository.save(any(Transaction.class))).thenReturn(savedTransaction);

		Transaction result = transactionService.addNewTransaction(dto, user);

		assertNotNull(result);

		assertEquals("Pix Mercado", result.getName());

		assertEquals(1, user.getTransactions().size());

		verify(transactionRepository).save(any(Transaction.class));

		verify(userRepository).save(user);
	}

	@Test
	void shouldInitializeTransactionsListWhenNull() {

		User user = new User();
		user.setTransactions(null);

		TransactionDTO dto = new TransactionDTO("Netflix", CategoryEnum.ENTERTAINMENT, 59.90f, false);

		Transaction savedTransaction = new Transaction(UUID.randomUUID(), "Netflix", 59.90f, false, Instant.now(),
				CategoryEnum.ENTERTAINMENT);

		when(transactionRepository.save(any(Transaction.class))).thenReturn(savedTransaction);

		Transaction result = transactionService.addNewTransaction(dto, user);

		assertNotNull(result);
		assertNotNull(user.getTransactions());
		assertEquals(1, user.getTransactions().size());

		verify(userRepository).save(user);
	}

	@Test
	void shouldThrowDatabaseExceptionWhenTransactionSaveFails() {

		User user = new User();

		TransactionDTO dto = new TransactionDTO("Pix", CategoryEnum.GENERAL, 100f, false);

		when(transactionRepository.save(any(Transaction.class))).thenThrow(new RuntimeException("Database Error"));

		DatabaseException exception = assertThrows(DatabaseException.class,
				() -> transactionService.addNewTransaction(dto, user));

		assertTrue(exception.getMessage().contains("Database exception. id Error creating transaction"));
	}

	@Test
	void shouldThrowDatabaseExceptionWhenUserSaveFails() {

		User user = new User();
		user.setTransactions(new ArrayList<>());

		TransactionDTO dto = new TransactionDTO("Pix", CategoryEnum.GENERAL, 100f, false);

		Transaction savedTransaction = new Transaction(UUID.randomUUID(), "Pix", 100f, false, Instant.now(),
				CategoryEnum.GENERAL);

		when(transactionRepository.save(any(Transaction.class))).thenReturn(savedTransaction);

		when(userRepository.save(any(User.class))).thenThrow(new RuntimeException("User Save Error"));

		DatabaseException exception = assertThrows(DatabaseException.class,
				() -> transactionService.addNewTransaction(dto, user));

		assertTrue(exception.getMessage().contains("Error creating transaction"));
	}

	// editTransaction
	@Test
	void editTransactionShouldThrowExceptionWhenDataIsNull() {

		UUID id = UUID.randomUUID();

		InvalidFieldException exception = assertThrows(InvalidFieldException.class,
				() -> transactionService.editTransaction(null, id));

		assertEquals("Invalid field exception. Id Transaction details not provided", exception.getMessage());
	}

	@Test
	void shouldThrowExceptionWhenIdIsNull() {

		TransactionDTO dto = new TransactionDTO("Pix", CategoryEnum.GENERAL, 100f, false);

		InvalidFieldException exception = assertThrows(InvalidFieldException.class,
				() -> transactionService.editTransaction(dto, null));

		assertEquals("Invalid field exception. Id Transaction ID not provided", exception.getMessage());
	}

	@Test
	void shouldThrowExceptionWhenTransactionNotFound() {

		UUID id = UUID.randomUUID();

		TransactionDTO dto = new TransactionDTO("Pix", CategoryEnum.GENERAL, 100f, false);

		when(transactionRepository.findById(id)).thenReturn(Optional.empty());

		ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
				() -> transactionService.editTransaction(dto, id));

		assertEquals("Resource not found. Id Transaction not found", exception.getMessage());
	}

	@Test
	void shouldThrowExceptionWhenNothingChanges() {

		UUID id = UUID.randomUUID();

		Transaction transaction = new Transaction(id, "Pix", 100f, false, Instant.now(), CategoryEnum.GENERAL);

		TransactionDTO dto = new TransactionDTO("Pix", CategoryEnum.GENERAL, 100f, false);

		when(transactionRepository.findById(id)).thenReturn(Optional.of(transaction));

		InvalidFieldException exception = assertThrows(InvalidFieldException.class,
				() -> transactionService.editTransaction(dto, id));

		assertEquals("Invalid field exception. Id There are no changes to be made.", exception.getMessage());

		verify(transactionRepository, never()).save(any());
	}

	@Test
	void shouldUpdateName() {

		UUID id = UUID.randomUUID();

		Transaction transaction = new Transaction(id, "Pix Antigo", 100f, false, Instant.now(), CategoryEnum.GENERAL);

		TransactionDTO dto = new TransactionDTO("Pix Novo", CategoryEnum.GENERAL, 100f, false);

		when(transactionRepository.findById(id)).thenReturn(Optional.of(transaction));

		when(transactionRepository.save(any(Transaction.class))).thenAnswer(invocation -> invocation.getArgument(0));

		Transaction result = transactionService.editTransaction(dto, id);

		assertEquals("Pix Novo", result.getName());

		verify(transactionRepository).save(transaction);
	}

	@Test
	void shouldUpdateValue() {

		UUID id = UUID.randomUUID();

		Transaction transaction = new Transaction(id, "Pix", 100f, false, Instant.now(), CategoryEnum.GENERAL);

		TransactionDTO dto = new TransactionDTO("Pix", CategoryEnum.GENERAL, 250f, false);

		when(transactionRepository.findById(id)).thenReturn(Optional.of(transaction));

		when(transactionRepository.save(any(Transaction.class))).thenAnswer(invocation -> invocation.getArgument(0));

		Transaction result = transactionService.editTransaction(dto, id);

		assertEquals(250f, result.getValue());
	}

	@Test
	void shouldUpdateCategory() {

		UUID id = UUID.randomUUID();

		Transaction transaction = new Transaction(id, "Pix", 100f, false, Instant.now(), CategoryEnum.GENERAL);

		TransactionDTO dto = new TransactionDTO("Pix", CategoryEnum.BILLS, 250f, false);

		when(transactionRepository.findById(id)).thenReturn(Optional.of(transaction));

		when(transactionRepository.save(any(Transaction.class))).thenAnswer(invocation -> invocation.getArgument(0));

		Transaction result = transactionService.editTransaction(dto, id);

		assertEquals(CategoryEnum.BILLS, result.getCategory());
	}

	@Test
	void shouldUpdateStatus() {

		UUID id = UUID.randomUUID();

		Transaction transaction = new Transaction(id, "Pix", 100f, true, Instant.now(), CategoryEnum.GENERAL);

		TransactionDTO dto = new TransactionDTO("Pix", CategoryEnum.BILLS, 100f, false);

		when(transactionRepository.findById(id)).thenReturn(Optional.of(transaction));

		when(transactionRepository.save(any(Transaction.class))).thenAnswer(invocation -> invocation.getArgument(0));

		Transaction result = transactionService.editTransaction(dto, id);

		assertEquals(false, result.getTransactionStatus());
	}

	@Test
	void shouldUpdateAllFields() {

		UUID id = UUID.randomUUID();

		Transaction transaction = new Transaction(id, "Pix", 100f, true, Instant.now(), CategoryEnum.GENERAL);

		TransactionDTO dto = new TransactionDTO("Mercado", CategoryEnum.DINING_OUT, 300f, false);

		when(transactionRepository.findById(id)).thenReturn(Optional.of(transaction));

		when(transactionRepository.save(any(Transaction.class))).thenAnswer(invocation -> invocation.getArgument(0));

		Transaction result = transactionService.editTransaction(dto, id);

		assertEquals("Mercado", result.getName());
		assertEquals(300f, result.getValue());
		assertEquals(false, result.getTransactionStatus());
		assertEquals(CategoryEnum.DINING_OUT, result.getCategory());

		verify(transactionRepository).save(transaction);
	}

	// deleteTransaction
	@Test
	void shouldDeleteTransactionSuccessfully() {

		UUID transactionId = UUID.randomUUID();
		UUID userId = UUID.randomUUID();

		Transaction transaction = new Transaction(transactionId, "Pix", 100f, true, Instant.now(),
				CategoryEnum.GENERAL);

		when(transactionRepository.findByIdAndUserId(transactionId, userId)).thenReturn(transaction);

		transactionService.deleteTransaction(transactionId, userId);

		verify(transactionRepository).findByIdAndUserId(transactionId, userId);

		verify(transactionRepository).delete(transaction);
	}

	@Test
	void deleteTransactionShouldThrowExceptionWhenTransactionNotFound() {

		UUID transactionId = UUID.randomUUID();
		UUID userId = UUID.randomUUID();

		when(transactionRepository.findByIdAndUserId(transactionId, userId)).thenReturn(null);

		ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
				() -> transactionService.deleteTransaction(transactionId, userId));

		assertEquals("Resource not found. Id Transaction not found", exception.getMessage());

		verify(transactionRepository).findByIdAndUserId(transactionId, userId);

		verify(transactionRepository, never()).delete(any());
	}
}
