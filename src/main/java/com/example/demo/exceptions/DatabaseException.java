package com.example.demo.exceptions;

public class DatabaseException extends RuntimeException {
	private static final long serialVersionUID = 8070883069217514113L;

	public DatabaseException(Object id) {
		
		super("Database exception. id " + id);
		
	}
	
}
