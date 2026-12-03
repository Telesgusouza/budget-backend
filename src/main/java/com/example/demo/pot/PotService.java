package com.example.demo.pot;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.GetMapping;

import com.example.demo.exceptions.AuthenticationRequiredOrFailed;
import com.example.demo.exceptions.DatabaseException;
import com.example.demo.exceptions.InvalidFieldException;
import com.example.demo.exceptions.ResourceNotFoundException;
import com.example.demo.user.User;
import com.example.demo.user.UserRepository;

import jakarta.transaction.Transactional;

@Service
public class PotService {

	@Autowired
	private PotRepository repo;

	@Autowired
	private UserRepository userRepository;

	public Page<Pot> getPotForPagination(UUID idUser, Pageable pageable) {

	    if (idUser == null) {
	        throw new IllegalArgumentException("User ID cannot be null.");
	    }

	    if (pageable == null) {
	        throw new IllegalArgumentException("Pageable cannot be null.");
	    }

	    if (!userRepository.existsById(idUser)) {
	        throw new ResourceNotFoundException("User not found.");
	    }

	    try {
	        return repo.findByUserId(idUser, pageable);
	    } catch (DataAccessException ex) {
	        throw new DatabaseException("Error accessing database.");
	    }
	}

	public ResponsePotHomeDTO getForHome(User user) {

    if (user == null) {
        throw new IllegalArgumentException("User cannot be null.");
    }

    List<Pot> pots = user.getPots();

    if (pots == null) {
        throw new IllegalStateException("User pots cannot be null.");
    }

    float total = 0.0f;
    List<PotHomeDTO> list = new ArrayList<>();

    int count = 0;

    for (Pot pot : pots) {

        if (pot == null) {
            continue;
        }

        Float currentValue = pot.getCurrentValue() != null
                ? pot.getCurrentValue()
                : 0.0f;

        total += currentValue;

        if (count < 3) { // ou < 3, dependendo da regra
            list.add(
                    new PotHomeDTO(
                            pot.getName(),
                            currentValue,
                            pot.getColor()
                    )
            );
            count++;
        }
    }

    return new ResponsePotHomeDTO(total, list);
}
	
	@Transactional
	public Pot addNewPot(PotDTO data, User user) {

	    if (data == null) {
	        throw new InvalidFieldException("Pot data cannot be null.");
	    }

	    if (user == null) {
	        throw new InvalidFieldException("User cannot be null.");
	    }

	    if (data.name() == null || data.name().isBlank()) {
	        throw new InvalidFieldException("Pot name cannot be empty.");
	    }

	    if (data.target() == null) {
	        throw new InvalidFieldException("Target cannot be null.");
	    }

	    if (data.target() < 0) {
	        throw new InvalidFieldException("Target cannot be negative.");
	    }
	    
	 

	    Pot pot = new Pot(
	            null,
	            data.name(),
	            0.0f,
	            data.target(),
	            data.color()
	    );

	    pot.setUser(user);

	    Pot savedPot;

	    try {
	        savedPot = repo.save(pot);
	    } catch (DataAccessException e) {
	        throw new DatabaseException("Error saving pot." + e);
	    }

	    if (user.getPots() == null) {
	        user.setPots(new ArrayList<>());
		    user.getPots().add(savedPot);
	    } else {
		    user.getPots().add(savedPot);    	
	    }


	    try {
	        userRepository.save(user);
	    } catch (DataAccessException e) {
	        throw new DatabaseException("Error updating user." + e);
	    }

	    return savedPot;
	}
	
	public void addOrWithdraw(addOrWithdrawDTO data, UUID id) {

	    if (id == null) {
	        throw new InvalidFieldException("Pot ID cannot be null.");
	    }

	    if (data == null) {
	        throw new InvalidFieldException("Data cannot be null.");
	    }

	    if (data.value() == null) {
	        throw new InvalidFieldException("Value cannot be null.");
	    }

	    Pot pot = repo.findById(id)
	            .orElseThrow(
	                    () -> new ResourceNotFoundException("Pot not found.")
	            );

	    if (data.value() < 0) {
	        throw new InvalidFieldException("Value cannot be negative.");
	    }

	    pot.setCurrentValue(data.value());

	    try {
	        repo.save(pot);
	    } catch (DataAccessException e) {
	        throw new DatabaseException(
	                "Error updating pot value. "+
	                e
	        );
	    }
	}

	public Pot editPot(PotDTO data, UUID id) {
		Pot pot = repo.findById(id).orElseThrow(() -> new IllegalArgumentException("Pot not found"));

		boolean changed = false;

		if (!Objects.equals(data.name(), pot.getName())) {
			pot.setName(data.name());
			changed = true;
		}

		if (!Objects.equals(data.target(), pot.getTargetValue())) {
			pot.setTargetValue(data.target());
			changed = true;
		}

		if (!Objects.equals(data.color(), pot.getColor())) {
			pot.setColor(data.color());
			changed = true;
		}

		if (!changed) {
			throw new InvalidFieldException("There are no changes to be made.");
		}

		return repo.save(pot);
	}

	@Transactional
	public void deletePot(UUID id, UUID userId) {

	    if (id == null) {
	        throw new InvalidFieldException("Pot ID cannot be null.");
	    }
	    
	    Pot pot = repo.findById(id)
	            .orElseThrow(() ->
	                    new ResourceNotFoundException("Pot not found.")
	            );
	    
	    if (!pot.getUser().getId().equals(userId)) {
	        throw new AuthenticationRequiredOrFailed(
	            "You do not have permission to delete this pot."
	        );
	    }

	    try {

	        repo.delete(pot);

	    } catch (DataIntegrityViolationException e) {

	        throw new DatabaseException(
	                "Cannot delete pot because it contains related records."
	        );

	    } catch (DataAccessException e) {

	        throw new DatabaseException(
	                "Error deleting pot." +
	                e
	        );
	    }
	}


}
