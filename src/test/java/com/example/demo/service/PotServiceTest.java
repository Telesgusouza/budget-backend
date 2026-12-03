package com.example.demo.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DataRetrievalFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import com.example.demo.exceptions.AuthenticationRequiredOrFailed;
import com.example.demo.exceptions.DatabaseException;
import com.example.demo.exceptions.InvalidFieldException;
import com.example.demo.exceptions.ResourceNotFoundException;
import com.example.demo.pot.Pot;
import com.example.demo.pot.PotDTO;
import com.example.demo.pot.PotRepository;
import com.example.demo.pot.PotService;
import com.example.demo.pot.ResponsePotHomeDTO;
import com.example.demo.pot.addOrWithdrawDTO;
import com.example.demo.user.User;
import com.example.demo.user.UserRepository;

@ExtendWith(MockitoExtension.class)
public class PotServiceTest {

	@Mock
	private PotRepository potRepository;

	@Mock
	private UserRepository userRepository;

	@InjectMocks
	private PotService service;

	// getPotForPagination
	@Test
	void shouldReturnPotPageSuccessfully() {

		UUID userId = UUID.randomUUID();
		Pageable pageable = PageRequest.of(0, 10);

		Pot pot = new Pot();

		Page<Pot> expectedPage = new PageImpl<>(List.of(pot));

		when(userRepository.existsById(userId)).thenReturn(true);

		when(potRepository.findByUserId(userId, pageable)).thenReturn(expectedPage);

		Page<Pot> result = service.getPotForPagination(userId, pageable);

		assertNotNull(result);
		assertEquals(1, result.getContent().size());

		verify(userRepository).existsById(userId);
		verify(potRepository).findByUserId(userId, pageable);
	}

	@Test
	void shouldThrowExceptionWhenUserIdIsNull() {

		Pageable pageable = PageRequest.of(0, 10);

		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> service.getPotForPagination(null, pageable));

		assertEquals("User ID cannot be null.", exception.getMessage());

		verifyNoInteractions(this.potRepository);
	}

	@Test
	void shouldThrowExceptionWhenPageableIsNull() {

		UUID userId = UUID.randomUUID();

		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> service.getPotForPagination(userId, null));

		assertEquals("Pageable cannot be null.", exception.getMessage());

		verifyNoInteractions(this.potRepository);
	}

	@Test
	void shouldReturnEmptyPageWhenUserHasNoPots() {

		UUID userId = UUID.randomUUID();
		Pageable pageable = PageRequest.of(0, 10);

		Page<Pot> emptyPage = Page.empty(pageable);

		when(userRepository.existsById(userId)).thenReturn(true);

		when(this.potRepository.findByUserId(userId, pageable)).thenReturn(emptyPage);

		Page<Pot> result = service.getPotForPagination(userId, pageable);

		assertNotNull(result);
		assertTrue(result.isEmpty());

		verify(userRepository).existsById(userId);
		verify(this.potRepository).findByUserId(userId, pageable);
	}

	@Test
	void shouldThrowDatabaseExceptionWhenRepositoryFails() {

		UUID userId = UUID.randomUUID();
		Pageable pageable = PageRequest.of(0, 10);

		when(userRepository.existsById(userId)).thenReturn(true);

		when(this.potRepository.findByUserId(userId, pageable))
				.thenThrow(new DataAccessResourceFailureException("DB Error"));

		DatabaseException exception = assertThrows(DatabaseException.class,
				() -> service.getPotForPagination(userId, pageable));

		assertEquals("Database exception. id Error accessing database.", exception.getMessage());
	}

	// getForHome
	@Test
	void shouldThrowExceptionWhenUserIsNull() {
		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> service.getForHome(null));

		assertEquals("User cannot be null.", exception.getMessage());
	}

	@Test
	void shouldThrowExceptionWhenUserPotsIsNull() {
		User user = mock(User.class);

		when(user.getPots()).thenReturn(null);

		IllegalStateException exception = assertThrows(IllegalStateException.class, () -> service.getForHome(user));

		assertEquals("User pots cannot be null.", exception.getMessage());
	}

	@Test
	void shouldReturnEmptyListAndZeroTotalWhenUserHasNoPots() {
		User user = mock(User.class);

		when(user.getPots()).thenReturn(Collections.emptyList());

		ResponsePotHomeDTO response = service.getForHome(user);

		assertEquals(0.0f, response.total());
		assertTrue(response.list().isEmpty());
	}

	@Test
	void shouldCalculateTotalAndReturnPotList() {
		User user = mock(User.class);

		Pot pot1 = mock(Pot.class);
		when(pot1.getName()).thenReturn("Casa");
		when(pot1.getCurrentValue()).thenReturn(100f);
		when(pot1.getColor()).thenReturn("#FF0000");

		Pot pot2 = mock(Pot.class);
		when(pot2.getName()).thenReturn("Viagem");
		when(pot2.getCurrentValue()).thenReturn(200f);
		when(pot2.getColor()).thenReturn("#00FF00");

		when(user.getPots()).thenReturn(Arrays.asList(pot1, pot2));

		ResponsePotHomeDTO response = service.getForHome(user);

		assertEquals(300f, response.total());
		assertEquals(2, response.list().size());

		assertEquals("Casa", response.list().get(0).name());
		assertEquals("Viagem", response.list().get(1).name());
	}

	@Test
	void shouldTreatNullCurrentValueAsZero() {
		User user = mock(User.class);

		Pot pot = mock(Pot.class);
		when(pot.getName()).thenReturn("Reserva");
		when(pot.getCurrentValue()).thenReturn(null);
		when(pot.getColor()).thenReturn("#0000FF");

		when(user.getPots()).thenReturn(Collections.singletonList(pot));

		ResponsePotHomeDTO response = service.getForHome(user);

		assertEquals(0f, response.total());
		assertEquals(1, response.list().size());
		assertEquals(0f, response.list().get(0).value());
	}

	@Test
	void shouldIgnoreNullPots() {
		User user = mock(User.class);

		Pot pot = mock(Pot.class);
		when(pot.getName()).thenReturn("Emergência");
		when(pot.getCurrentValue()).thenReturn(150f);
		when(pot.getColor()).thenReturn("#FFFF00");

		when(user.getPots()).thenReturn(Arrays.asList(null, pot));

		ResponsePotHomeDTO response = service.getForHome(user);

		assertEquals(150f, response.total());
		assertEquals(1, response.list().size());
	}

	// addNewPot
	@Test
	void shouldThrowWhenDataIsNull() {

		User user = mock(User.class);

		InvalidFieldException exception = assertThrows(InvalidFieldException.class,
				() -> service.addNewPot(null, user));

		assertEquals("Invalid field exception. Id Pot data cannot be null.", exception.getMessage());
	}

	@Test
	void shouldThrowWhenUserIsNull() {

		PotDTO data = new PotDTO("Casa", 1000f, "#FFFFFF");

		InvalidFieldException exception = assertThrows(InvalidFieldException.class,
				() -> service.addNewPot(data, null));

		assertEquals("Invalid field exception. Id User cannot be null.", exception.getMessage());
	}

	@Test
	void shouldThrowWhenNameIsNull() {

		User user = mock(User.class);

		PotDTO data = new PotDTO(null, 1000f, "#FFFFFF");

		InvalidFieldException exception = assertThrows(InvalidFieldException.class,
				() -> service.addNewPot(data, user));

		assertEquals("Invalid field exception. Id Pot name cannot be empty.", exception.getMessage());
	}

	@Test
	void shouldThrowWhenNameIsBlank() {

		User user = mock(User.class);

		PotDTO data = new PotDTO("   ", 1000f, "#FFFFFF");

		InvalidFieldException exception = assertThrows(InvalidFieldException.class,
				() -> service.addNewPot(data, user));

		assertEquals("Invalid field exception. Id Pot name cannot be empty.", exception.getMessage());
	}

	@Test
	void shouldThrowWhenTargetIsNull() {

		User user = mock(User.class);

		PotDTO data = new PotDTO("Casa", null, "#FFFFFF");

		InvalidFieldException exception = assertThrows(InvalidFieldException.class,
				() -> service.addNewPot(data, user));

		assertEquals("Invalid field exception. Id Target cannot be null.", exception.getMessage());
	}

	@Test
	void shouldThrowWhenTargetIsNegative() {

		User user = mock(User.class);

		PotDTO data = new PotDTO("Casa", -100f, "#FFFFFF");

		InvalidFieldException exception = assertThrows(InvalidFieldException.class,
				() -> service.addNewPot(data, user));

		assertEquals("Invalid field exception. Id Target cannot be negative.", exception.getMessage());
	}

	@Test
	void shouldThrowDatabaseExceptionWhenSavingPotFails() {

		User user = mock(User.class);

		PotDTO data = new PotDTO("Casa", 1000f, "#FFFFFF");

		when(potRepository.save(any(Pot.class))).thenThrow(new DataAccessResourceFailureException("error"));

		DatabaseException exception = assertThrows(DatabaseException.class, () -> service.addNewPot(data, user));

		assertTrue(exception.getMessage().contains("Database exception. id Error saving pot."));
	}

	@Test
	void shouldThrowDatabaseExceptionWhenUpdatingUserFails() {

		User user = mock(User.class);
		UUID id = UUID.randomUUID();

		PotDTO data = new PotDTO("Casa", 1000f, "#FFFFFF");

		Pot savedPot = new Pot(id, "Casa", 0f, 1000f, "#FFFFFF");

		List<Pot> pots = new ArrayList<>();

		when(potRepository.save(any(Pot.class))).thenReturn(savedPot);

		when(user.getPots()).thenReturn(pots);

		when(userRepository.save(user)).thenThrow(new DataAccessResourceFailureException("error"));

		DatabaseException exception = assertThrows(DatabaseException.class, () -> service.addNewPot(data, user));

		assertTrue(exception.getMessage().contains("Error updating user."));
	}

	@Test
	void shouldCreatePotSuccessfully() {

		User user = mock(User.class);

		PotDTO data = new PotDTO("Casa", 5000f, "#FF0000");

		UUID id = UUID.randomUUID();

		Pot savedPot = new Pot(id, "Casa", 0f, 5000f, "#FF0000");

		List<Pot> pots = new ArrayList<>();

		when(user.getPots()).thenReturn(pots);

		when(potRepository.save(any(Pot.class))).thenReturn(savedPot);

		when(userRepository.save(user)).thenReturn(user);

		Pot result = service.addNewPot(data, user);

		assertNotNull(result);
		assertEquals(savedPot, result);

		assertEquals(1, pots.size());
		assertTrue(pots.contains(savedPot));

		verify(potRepository).save(any(Pot.class));
		verify(userRepository).save(user);
	}

	@Test
	void shouldInitializePotListWhenUserPotsIsNull() {

		User user = mock(User.class);

		PotDTO data = new PotDTO("Viagem", 2000f, "#00FF00");

		UUID id = UUID.randomUUID();

		Pot savedPot = new Pot(id, "Viagem", 0f, 2000f, "#00FF00");

		List<Pot> pots = new ArrayList<>();

		when(user.getPots()).thenReturn(null).thenReturn(pots);

		when(potRepository.save(any(Pot.class))).thenReturn(savedPot);
		when(userRepository.save(user)).thenReturn(user);

		service.addNewPot(data, user);

		verify(user).setPots(any(ArrayList.class));
		verify(userRepository).save(user);
	}

	@Test
	void shouldCreatePotWithCorrectValues() {

		User user = mock(User.class);

		PotDTO data = new PotDTO("Emergência", 3000f, "#123456");

		when(user.getPots()).thenReturn(new ArrayList<>());

		when(potRepository.save(any(Pot.class))).thenAnswer(invocation -> invocation.getArgument(0));

		service.addNewPot(data, user);

		ArgumentCaptor<Pot> captor = ArgumentCaptor.forClass(Pot.class);

		verify(potRepository).save(captor.capture());

		Pot createdPot = captor.getValue();

		assertEquals("Emergência", createdPot.getName());
		assertEquals(3000f, createdPot.getTargetValue());
		assertEquals(0f, createdPot.getCurrentValue());
		assertEquals("#123456", createdPot.getColor());
		assertEquals(user, createdPot.getUser());
	}

	// addOrWithdraw
	@Test
	void shouldThrowExceptionWhenIdIsNull() {

		addOrWithdrawDTO dto = new addOrWithdrawDTO(100f);

		InvalidFieldException exception = assertThrows(InvalidFieldException.class,
				() -> service.addOrWithdraw(dto, null));

		assertEquals("Invalid field exception. Id Pot ID cannot be null.", exception.getMessage());
	}

	@Test
	void shouldThrowExceptionWhenDataIsNull() {

		UUID id = UUID.randomUUID();

		InvalidFieldException exception = assertThrows(InvalidFieldException.class,
				() -> service.addOrWithdraw(null, id));

		assertEquals("Invalid field exception. Id Data cannot be null.", exception.getMessage());
	}

	@Test
	void shouldThrowExceptionWhenValueIsNull() {

		UUID id = UUID.randomUUID();

		addOrWithdrawDTO dto = new addOrWithdrawDTO(null);

		InvalidFieldException exception = assertThrows(InvalidFieldException.class,
				() -> service.addOrWithdraw(dto, id));

		assertEquals("Invalid field exception. Id Value cannot be null.", exception.getMessage());
	}

	@Test
	void shouldThrowExceptionWhenPotIsNotFound() {

		UUID id = UUID.randomUUID();

		addOrWithdrawDTO dto = new addOrWithdrawDTO(100f);

		when(potRepository.findById(id)).thenReturn(Optional.empty());

		ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
				() -> service.addOrWithdraw(dto, id));

		assertEquals("Resource not found. Id Pot not found.", exception.getMessage());
	}

	@Test
	void shouldThrowExceptionWhenValueIsNegative() {

		UUID id = UUID.randomUUID();

		Pot pot = mock(Pot.class);

		addOrWithdrawDTO dto = new addOrWithdrawDTO(-100f);

		when(potRepository.findById(id)).thenReturn(Optional.of(pot));

		InvalidFieldException exception = assertThrows(InvalidFieldException.class,
				() -> service.addOrWithdraw(dto, id));

		assertEquals("Invalid field exception. Id Value cannot be negative.", exception.getMessage());

		verify(potRepository, never()).save(any());
	}

	@Test
	void shouldThrowDatabaseExceptionWhenSaveFails() {

		UUID id = UUID.randomUUID();

		Pot pot = mock(Pot.class);

		addOrWithdrawDTO dto = new addOrWithdrawDTO(100f);

		when(potRepository.findById(id)).thenReturn(Optional.of(pot));

		when(potRepository.save(any(Pot.class))).thenThrow(new DataAccessResourceFailureException("database error"));

		DatabaseException exception = assertThrows(DatabaseException.class, () -> service.addOrWithdraw(dto, id));

		assertTrue(exception.getMessage().contains("Error updating pot value."));
	}

	@Test
	void shouldUpdatePotValueSuccessfully() {

		UUID id = UUID.randomUUID();

		Pot pot = mock(Pot.class);

		addOrWithdrawDTO dto = new addOrWithdrawDTO(500f);

		when(potRepository.findById(id)).thenReturn(Optional.of(pot));

		service.addOrWithdraw(dto, id);

		verify(pot).setCurrentValue(500f);
		verify(potRepository).save(pot);
	}

	@Test
	void shouldSavePotWithUpdatedValue() {

		UUID id = UUID.randomUUID();

		Pot pot = new Pot();
		pot.setCurrentValue(100f);

		addOrWithdrawDTO dto = new addOrWithdrawDTO(1000f);

		when(potRepository.findById(id)).thenReturn(Optional.of(pot));

		service.addOrWithdraw(dto, id);

		assertEquals(1000f, pot.getCurrentValue());

		verify(potRepository).save(pot);
	}

	// editPot
	@Test
	void shouldThrowExceptionWhenPotNotFound() {

		UUID id = UUID.randomUUID();

		PotDTO dto = new PotDTO("Casa", 1000f, "#FF0000");

		when(potRepository.findById(id)).thenReturn(Optional.empty());

		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> service.editPot(dto, id));

		assertEquals("Pot not found", exception.getMessage());
	}

	@Test
	void shouldThrowExceptionWhenThereAreNoChanges() {

		UUID id = UUID.randomUUID();

		Pot pot = mock(Pot.class);

		when(pot.getName()).thenReturn("Casa");
		when(pot.getTargetValue()).thenReturn(1000f);
		when(pot.getColor()).thenReturn("#FF0000");

		PotDTO dto = new PotDTO("Casa", 1000f, "#FF0000");

		when(potRepository.findById(id)).thenReturn(Optional.of(pot));

		InvalidFieldException exception = assertThrows(InvalidFieldException.class, () -> service.editPot(dto, id));

		assertEquals("Invalid field exception. Id There are no changes to be made.", exception.getMessage());

		verify(potRepository, never()).save(any());
	}

	@Test
	void shouldUpdateOnlyName() {

		UUID id = UUID.randomUUID();

		Pot pot = mock(Pot.class);

		when(pot.getName()).thenReturn("Casa");
		when(pot.getTargetValue()).thenReturn(1000f);
		when(pot.getColor()).thenReturn("#FF0000");

		PotDTO dto = new PotDTO("Viagem", 1000f, "#FF0000");

		when(potRepository.findById(id)).thenReturn(Optional.of(pot));

		when(potRepository.save(pot)).thenReturn(pot);

		Pot result = service.editPot(dto, id);

		verify(pot).setName("Viagem");
		verify(pot, never()).setTargetValue(any());
		verify(pot, never()).setColor(any());

		verify(potRepository).save(pot);

		assertEquals(pot, result);
	}

	@Test
	void shouldUpdateOnlyTarget() {

		UUID id = UUID.randomUUID();

		Pot pot = mock(Pot.class);

		when(pot.getName()).thenReturn("Casa");
		when(pot.getTargetValue()).thenReturn(1000f);
		when(pot.getColor()).thenReturn("#FF0000");

		PotDTO dto = new PotDTO("Casa", 2000f, "#FF0000");

		when(potRepository.findById(id)).thenReturn(Optional.of(pot));

		when(potRepository.save(pot)).thenReturn(pot);

		service.editPot(dto, id);

		verify(pot).setTargetValue(2000f);
		verify(pot, never()).setName(any());
		verify(pot, never()).setColor(any());
	}

	@Test
	void shouldUpdateOnlyColor() {

		UUID id = UUID.randomUUID();

		Pot pot = mock(Pot.class);

		when(pot.getName()).thenReturn("Casa");
		when(pot.getTargetValue()).thenReturn(1000f);
		when(pot.getColor()).thenReturn("#FF0000");

		PotDTO dto = new PotDTO("Casa", 1000f, "#00FF00");

		when(potRepository.findById(id)).thenReturn(Optional.of(pot));

		when(potRepository.save(pot)).thenReturn(pot);

		service.editPot(dto, id);

		verify(pot).setColor("#00FF00");
		verify(pot, never()).setName(any());
		verify(pot, never()).setTargetValue(any());
	}

	@Test
	void shouldUpdateAllFields() {

		UUID id = UUID.randomUUID();

		Pot pot = mock(Pot.class);

		when(pot.getName()).thenReturn("Casa");
		when(pot.getTargetValue()).thenReturn(1000f);
		when(pot.getColor()).thenReturn("#FF0000");

		PotDTO dto = new PotDTO("Viagem", 5000f, "#00FF00");

		when(potRepository.findById(id)).thenReturn(Optional.of(pot));

		when(potRepository.save(pot)).thenReturn(pot);

		Pot result = service.editPot(dto, id);

		verify(pot).setName("Viagem");
		verify(pot).setTargetValue(5000f);
		verify(pot).setColor("#00FF00");

		verify(potRepository).save(pot);

		assertEquals(pot, result);
	}

	@Test
	void shouldReturnSavedPot() {

		UUID id = UUID.randomUUID();

		Pot pot = mock(Pot.class);

		when(pot.getName()).thenReturn("Casa");
		when(pot.getTargetValue()).thenReturn(1000f);
		when(pot.getColor()).thenReturn("#FF0000");

		PotDTO dto = new PotDTO("Novo Nome", 1000f, "#FF0000");

		Pot savedPot = mock(Pot.class);

		when(potRepository.findById(id)).thenReturn(Optional.of(pot));

		when(potRepository.save(pot)).thenReturn(savedPot);

		Pot result = service.editPot(dto, id);

		assertEquals(savedPot, result);
	}

	// deletePot
	@Test
	void shouldDeletePotSuccessfully() {
		UUID potId = UUID.randomUUID();
		UUID userId = UUID.randomUUID();

		Pot pot = mock(Pot.class);
		User user = mock(User.class);

		when(potRepository.findById(potId)).thenReturn(Optional.of(pot));
		when(pot.getUser()).thenReturn(user);
		when(user.getId()).thenReturn(userId);

		service.deletePot(potId, userId);

		verify(potRepository).delete(pot);
	}

	@Test
	void shouldThrowExceptionWhenPotIdIsNull() {

		InvalidFieldException exception = assertThrows(InvalidFieldException.class,
				() -> service.deletePot(null, UUID.randomUUID()));

		assertEquals("Invalid field exception. Id Pot ID cannot be null.", exception.getMessage());

		verify(potRepository, never()).findById(any());
		verify(potRepository, never()).delete(any());
	}

	@Test
	void shouldThrowExceptionWhenPotNotFoundDeletepot() {
		UUID potId = UUID.randomUUID();
		UUID userId = UUID.randomUUID();

		when(potRepository.findById(potId)).thenReturn(Optional.empty());

		ResourceNotFoundException exception = assertThrows(ResourceNotFoundException.class,
				() -> service.deletePot(potId, userId));

		assertEquals("Resource not found. Id Pot not found.", exception.getMessage());

		verify(potRepository, never()).delete(any());
	}

	@Test
	void shouldThrowExceptionWhenUserDoesNotOwnPot() {
		UUID potId = UUID.randomUUID();
		UUID ownerId = UUID.randomUUID();
		UUID requesterId = UUID.randomUUID();

		Pot pot = mock(Pot.class);
		User user = mock(User.class);

		when(potRepository.findById(potId)).thenReturn(Optional.of(pot));
		when(pot.getUser()).thenReturn(user);
		when(user.getId()).thenReturn(ownerId);

		AuthenticationRequiredOrFailed exception = assertThrows(AuthenticationRequiredOrFailed.class,
				() -> service.deletePot(potId, requesterId));

		assertEquals("Authentication required or failed. ID You do not have permission to delete this pot.",
				exception.getMessage());

		verify(potRepository, never()).delete(any());
	}

	@Test
	void shouldThrowDatabaseExceptionWhenIntegrityViolationOccurs() {
		UUID potId = UUID.randomUUID();
		UUID userId = UUID.randomUUID();

		Pot pot = mock(Pot.class);
		User user = mock(User.class);

		when(potRepository.findById(potId)).thenReturn(Optional.of(pot));
		when(pot.getUser()).thenReturn(user);
		when(user.getId()).thenReturn(userId);

		doThrow(new DataIntegrityViolationException("constraint")).when(potRepository).delete(pot);

		DatabaseException exception = assertThrows(DatabaseException.class, () -> service.deletePot(potId, userId));

		assertEquals("Database exception. id Cannot delete pot because it contains related records.",
				exception.getMessage());
	}

	@Test
	void shouldThrowDatabaseExceptionWhenDataAccessExceptionOccurs() {
		UUID potId = UUID.randomUUID();
		UUID userId = UUID.randomUUID();

		Pot pot = mock(Pot.class);
		User user = mock(User.class);

		when(potRepository.findById(potId)).thenReturn(Optional.of(pot));
		when(pot.getUser()).thenReturn(user);
		when(user.getId()).thenReturn(userId);

		doThrow(new DataRetrievalFailureException("database error")).when(potRepository).delete(pot);

		DatabaseException exception = assertThrows(DatabaseException.class, () -> service.deletePot(potId, userId));

		assertTrue(exception.getMessage().contains("Error deleting pot."));
	}

}
