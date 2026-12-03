package com.example.demo.transaction;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.imageio.ImageIO;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.io.RandomAccessReadBuffer;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.example.demo.exceptions.AuthenticationRequiredOrFailed;
import com.example.demo.exceptions.DatabaseException;
import com.example.demo.exceptions.InvalidFieldException;
import com.example.demo.exceptions.ResourceNotFoundException;
import com.example.demo.user.User;
import com.example.demo.user.UserRepository;

import net.sourceforge.tess4j.Tesseract;
import net.sourceforge.tess4j.TesseractException;

@Service
public class TransactionService {

	@Autowired
	private TransactionRepository transactionRepository;

	@Autowired
	private UserRepository userRepository;

	public Transaction extract(
	        MultipartFile file,
	        otherPaymentReceiptDetailsDTO data,
	        User user) throws IOException {

	    if (file == null || file.isEmpty()) {
	        throw new InvalidFieldException("Empty or invalid file");
	    }

	    if (user == null) {
	        throw new AuthenticationRequiredOrFailed("User not specified");
	    }

	    String filename = file.getOriginalFilename();

	    if (filename == null) {
	        throw new InvalidFieldException("Invalid file name");
	    }

	    KeyDetailsOfThePaymentReceiptDTO extraction;

	    if (filename.toLowerCase().endsWith(".pdf")) {
	        extraction = extractPDF(file);
	    } else {
	        extraction = extractImage(file);
	    }

	    Transaction transaction = new Transaction(
	            null,
	            extraction.name(),
	            extraction.value(),
	            data.statusTransaction(),
	            extraction.date(),
	            data.category()
	    );

	    return saveTransaction(transaction, user);
	}

	private KeyDetailsOfThePaymentReceiptDTO extractPDF(
	        MultipartFile file) throws IOException {

	    try (PDDocument document =
	                 Loader.loadPDF(
	                         new RandomAccessReadBuffer(file.getInputStream()))) {

	        PDFTextStripper stripper = new PDFTextStripper();

	        String textExtracted = stripper.getText(document)
	                .replaceAll("\\s+", " ")
	                .trim();

	        String isPicpay =
	                extractWithRegex(textExtracted,
	                        "PICPAY ID da transação", 0);

	        if (!isPicpay.isBlank()) {
	            return extractPicpay(textExtracted);
	        }

	        String isBradesco =
	                extractWithRegex(textExtracted,
	                        "Transação concluída pelo BRADESCO", 0);

	        if (!isBradesco.isBlank()) {
	            return extractBradesco(textExtracted);
	        }

	        throw new ResourceNotFoundException(
	                "Unrecognized receipt");
	    }
	}
	
	private KeyDetailsOfThePaymentReceiptDTO extractImage(
	        MultipartFile file) {

	    try {

	        if (file == null || file.isEmpty()) {
	            throw new InvalidFieldException(
	                    "Invalid or empty file");
	        }

	        Tesseract tesseract = new Tesseract();
	        tesseract.setDatapath(
	                "/usr/share/tesseract-ocr/4.00/tessdata");
	        tesseract.setLanguage("por");

	        BufferedImage image =
	                ImageIO.read(file.getInputStream());

	        if (image == null) {
	            throw new InvalidFieldException(
	                    "File is not a valid image");
	        }

	        String text = tesseract.doOCR(image);

	        text = text
	                .replaceAll("\\s+", " ")
	                .trim();

	        if (text.contains("nubank.com.br/contatostouvidoria")) {
	            return extractNubank(text);
	        }

	        if (text.contains("Detalhes do remetente Instituição 99Pay")) {
	            return extract99Pay(text);
	        }

	        if (text.contains("C6bsN« Pix em Pix andamento realizado")) {
	            return extractC6Bank(text);
	        }

	        if (text.contains("Santander Comprovante do pagamento")) {
	            return extractSantander(text);
	        }

	        if (text.contains("Uber Conta | »digio ")) {
	        	
	            return extractUber(text);
	        }
	        
	        String isUber = extractWithRegex(text, "Uber Conta | »digio ", 0);

	        if (isUber != "") {
				return extractUber(text);
			}
	        
	        throw new ResourceNotFoundException(
	                "Unrecognized receipt");

	    } catch (IOException e) {

	        throw new ResourceNotFoundException(
	                "Error reading uploaded image " + e
	                );
	        
	    } catch (TesseractException e) {

	        throw new ResourceNotFoundException(
	                "Error while performing OCR " + 
	                e);

	    } catch (Exception e) {

	        throw new ResourceNotFoundException(
	                "Error processing receipt " +
	                e);
	    }
	}
	
	private KeyDetailsOfThePaymentReceiptDTO extractNubank(String text) {
		
		String destinationName = extractWithRegex(text, "Destino\\s+Nome\\s+([A-Za-zÀ-ÿ\\s]+?)\\s+CPF", 1);
		String extractValue = extractWithRegex(text, "Valor\\s+(R\\$\\s?\\d{1,3}(?:\\.\\d{3})*,\\d{2})", 1)
				.replace("R$", "")
				.replace(",", ".");
		String extractDate = extractWithRegex(text, "(\\d{2}\\s+[A-Z]{3}\\s+\\d{4})", 1)
				.replace(" ", "/");
		Instant date = formatDate(extractDate);
		Float value = Float.parseFloat(extractValue);
		
		KeyDetailsOfThePaymentReceiptDTO response = new KeyDetailsOfThePaymentReceiptDTO(destinationName, value, date);
		
		return response;
	}
	
	private KeyDetailsOfThePaymentReceiptDTO extract99Pay(String text){
		
		String name = extractWithRegex(text, "Transferir\\s+para\\s+([A-Za-zÀ-ÿ\\s]+?)\\s+Data", 1);
		
		String extractValue = extractWithRegex(text, "concluída\\s+LR\\s+(R\\$\\s?\\d{1,3}(?:\\.\\d{3})*,\\d{2})", 1)
				.replace("R$", "")
				.replace(",", ".");
		String extractDate = extractWithRegex(text, "Data\\s+de\\s+pagamento\\s+(\\d{2}/\\d{2}/\\d{2})", 1);
		extractDate = extractDate.replaceAll("(\\d{2}/\\d{2}/)(\\d{2})", "$120$2");
		
		Float value = Float.parseFloat(extractValue);
		Instant date = this.formatDate(extractDate);
		
		KeyDetailsOfThePaymentReceiptDTO response = new KeyDetailsOfThePaymentReceiptDTO(name, value, date);
		
		return response;
	}
	
	private KeyDetailsOfThePaymentReceiptDTO extractC6Bank(String text){
		String name = extractWithRegex(text, "es\\s+([A-Za-zÀ-ÿ\\s]+?)\\s+Banco", 1);

		String extractValue = extractWithRegex(text, "Valor\\s+(R\\$\\s?\\d{1,3}(?:\\.\\d{3})*,\\d{2})", 1)
				.replace("R$", "")
				.replace(",", ".");
		String extractDate = extractWithRegex(text, "andamento\\s+realizado!\\s+(\\d{2}/\\d{2}/\\d{4})", 1);
		
		Float value = Float.parseFloat(extractValue);
		Instant date = formatDate(extractDate);
		
		KeyDetailsOfThePaymentReceiptDTO response = new KeyDetailsOfThePaymentReceiptDTO(name, value, date);

		return response;
	}
	
	private KeyDetailsOfThePaymentReceiptDTO extractSantander(String text){
		
		String name = extractWithRegex(text, " Dados\\s+do\\s+recebedor\\s+Para\\s+([A-Za-zÀ-ÿ\\s]+?)\\s+CPF", 1);
		String extractValue = extractWithRegex(text, "Valor\\s+pago\\s+(R\\$\\s?\\d{1,3}(?:\\.\\d{3})*,\\d{2})", 1)
				.replace("R$", "")
				.replace(",", ".");
		String extractDate = extractWithRegex(text, "Comprovante\\s+do\\s+pagamento\\s+(\\d{2}/\\d{2}/\\d{4})", 1);
		
		Float value = Float.parseFloat(extractValue);
		Instant date = formatDate(extractDate);
		
		KeyDetailsOfThePaymentReceiptDTO response = new KeyDetailsOfThePaymentReceiptDTO(name, value, date);
		
		return response;
	}
	
	private KeyDetailsOfThePaymentReceiptDTO extractUber(String text){
	
		String name = extractWithRegex(text, "QUEM\\s+RECEBEU\\s+Nome\\s+([A-Za-zÀ-ÿ\\s]+?)\\s+CPF", 1);
		
		if (name == "") {
			// CNPJ
			name = extractWithRegex(text, "QUEM\\s+RECEBEU\\s+Nome\\s+([A-Za-zÀ-ÿ\\s]+?)\\s+CNPJ", 1);
		}
		
		String extractValue = extractWithRegex(text, "Valor\\s+(R\\$\\s?\\d{1,3}(?:\\.\\d{3})*,\\d{2})", 1)
				.replace("R$", "")
				.replace(",", ".");
		
		String extractDate = extractWithRegex(text, "Transferido\\s+em\\s+(\\d{2}/\\d{2}/\\d{4})", 1);
		
		// date
		Instant date = formatDate(extractDate);
		
		Float value = Float.parseFloat(extractValue);
		
		KeyDetailsOfThePaymentReceiptDTO response = new KeyDetailsOfThePaymentReceiptDTO(name, value, date);
		
		return response;
		
	}
	
	private KeyDetailsOfThePaymentReceiptDTO extractPicpay(
			String text 
			) {

		text = text.replaceAll("\\s+", " ").trim();

		String destinationName = extractWithRegex(text, "Para\\s+([A-Za-zÀ-ÖØ-öø-ÿ\\s]+)\\s+\\*+[^\\s]*", 1);

		if (destinationName == "") {
			destinationName = extractWithRegex(text,
					"Para\\s+([A-ZÀ-Ú0-9\\s\\.]+?)\\s*\\d{2}\\.\\d{3}\\.\\d{3}/\\d{4}[\\-–—]\\d{2}", 1);
		}

		String dateTime = extractWithRegex(text, "Pix\\s+(\\d{2}/[A-Za-z]{3}/\\d{4})\\s+-", 1).trim();

		Instant dateFormat = formatDate(dateTime);

		String value = extractWithRegex(text, "Valor (R\\$\\s*\\d{1,3}(\\.\\d{3})*,\\d{2})", 1);
		String valueFormat = value.replace("R$ ", "").replace(",", ".");
		
		KeyDetailsOfThePaymentReceiptDTO response = new KeyDetailsOfThePaymentReceiptDTO(destinationName, Float.parseFloat(valueFormat), dateFormat);
		
		return response;
	}

	private KeyDetailsOfThePaymentReceiptDTO extractBradesco(String text) {

		text = text.replaceAll("\\s+", " ").trim();

		String destinationName = extractWithRegex(text, "DADOS DE QUEM VAI RECEBER\\s+Nome:\\s*([^\\n]+?)\\s+CPF", 1);

		String extractValue = extractWithRegex(text, "DADOS DO PAGAMENTO\\s+Valor:\\s*([^\\n]+?)\\s+Data", 1);
		Float value = Float.parseFloat(extractValue.replace("R$ ", " ").replace(".", "").replace(",", "."));

		String extractDate = extractWithRegex(text, "Data e Hora:\\s+(\\d{2}/\\d{2}/\\d{4})\\s+-", 1);
		Instant date = formatDate(extractDate);
		
		KeyDetailsOfThePaymentReceiptDTO response = new KeyDetailsOfThePaymentReceiptDTO(destinationName, value, date);

		return response;
	}

	private String extractWithRegex(String text, String regex, Integer group) {

		Pattern valuePattern = Pattern.compile(regex);
		Matcher valueMatcher = valuePattern.matcher(text);

		if (valueMatcher.find()) {
			if (group == 1) {
				return valueMatcher.group(1).trim();
			}

			return valueMatcher.group();
		} else {
			return "";
		}

	}

	private Instant formatDate(String dateTime) {
		
		dateTime = dateTime.toLowerCase();
		
		String date = dateTime.replace("/jan/", "/01/").replace("/fev/", "/02/").replace("/mar/", "/03/")
				.replace("/abr/", "/04/").replace("/mai/", "/05/").replace("/jun/", "/06/").replace("/jul/", "/07/")
				.replace("/ago/", "/08/").replace("/set/", "/09/").replace("/out/", "/10/").replace("/nov/", "/11/")
				.replace("/dez/", "/12/");

		DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.forLanguageTag("pt-BR"));
		LocalDate localDate = LocalDate.parse(date, formatter);
		return localDate.atStartOfDay(ZoneId.systemDefault()).toInstant();
	}
	
	private Transaction saveTransaction(
	        Transaction transaction,
	        User user) {

	    try {

	        transaction.setUser(user);

	        Transaction response =
	                transactionRepository.save(transaction);

	        if (user.getTransactions() == null) {
	            user.setTransactions(new ArrayList<>());
	        }

	        user.getTransactions().add(response);

	        userRepository.save(user);

	        return response;

	    } catch (Exception e) {
	        throw new DatabaseException(
	                "Error saving transaction " +
	                e);
	    }
	}

	//

	@Transactional(readOnly = true)
	public Page<Transaction> getTransactionsPageable(
	        Pageable pageable, User user) {

	    if (pageable == null) {
	        throw new InvalidFieldException(
	                "Pageable cannot be null");
	    }

	    try {

	    	return transactionRepository.findByUser(user, pageable);

	    } catch (DataAccessException e) {

	        throw new ResourceNotFoundException(
	                "Error retrieving transactions " +
	                e);
	    }
	}

	public List<TransactionsResponseHomeDTO> getForHomeTransactions(
	        User user) {

	    if (user == null) {
	        throw new AuthenticationRequiredOrFailed(
	                "User not specified");
	    }

	    List<Transaction> transactions =
	            user.getTransactions();

	    if (transactions == null ||
	        transactions.isEmpty()) {
	        return Collections.emptyList();
	    }

	    int max = Math.min(transactions.size(), 6);

	    List<TransactionsResponseHomeDTO> response =
	            new ArrayList<>(max);

	    for (int i = 0; i < max; i++) {

	        Transaction transaction =
	                transactions.get(i);

	        if (transaction == null) {
	            continue;
	        }

	        response.add(
	                new TransactionsResponseHomeDTO(
	                        transaction.getId(),
	                        transaction.getName(),
	                        transaction.getDate(),
	                        transaction.getValue(),
	                        transaction.getTransactionStatus()
	                )
	        );
	    }

	    return response;
	}

	@Transactional
	public Transaction addNewTransaction(
	        TransactionDTO data,
	        User user) {

	    if (data == null) {
	        throw new InvalidFieldException(
	                "Transaction details not provided");
	    }

	    if (user == null) {
	        throw new AuthenticationRequiredOrFailed(
	                "User not specified");
	    }

	    if (data.name() == null || data.name().isBlank()) {
	        throw new InvalidFieldException(
	                "Transaction name is required");
	    }

	    try {

	        Transaction transaction = new Transaction(
	                null,
	                data.name(),
	                data.value(),
	                data.statusValue(),
	                Instant.now(),
	                data.category()
	        );

	        transaction.setUser(user);

	        Transaction saved =
	                transactionRepository.save(transaction);

	        if (user.getTransactions() == null) {
	            user.setTransactions(new ArrayList<>());
	        }

	        user.getTransactions().add(saved);

	        userRepository.save(user);

	        return saved;

	    } catch (Exception e) {

	        throw new DatabaseException(
	                "Error creating transaction " +
	                e);
	    }
	}
	
	@Transactional
	public Transaction editTransaction(
	        TransactionDTO data,
	        UUID id) {

	    if (data == null) {
	        throw new InvalidFieldException(
	                "Transaction details not provided");
	    }

	    if (id == null) {
	        throw new InvalidFieldException(
	                "Transaction ID not provided");
	    }

	    Transaction transaction =
	            transactionRepository.findById(id)
	                    .orElseThrow(() ->
	                            new ResourceNotFoundException("Transaction not found"));

	    boolean changed = false;

	    if (!Objects.equals(
	            data.name(),
	            transaction.getName())) {

	        transaction.setName(data.name());
	        changed = true;
	    }

	    if (!Objects.equals(
	            data.category(),
	            transaction.getCategory())) {

	        transaction.setCategory(data.category());
	        changed = true;
	    }

	    if (!Objects.equals(
	            data.value(),
	            transaction.getValue())) {

	        transaction.setValue(data.value());
	        changed = true;
	    }

	    if (!Objects.equals(
	            data.statusValue(),
	            transaction.getTransactionStatus())) {

	        transaction.setTransactionStatus(
	                data.statusValue());

	        changed = true;
	    }

	    if (!changed) {
	        throw new InvalidFieldException("There are no changes to be made.");
	    }

	    return transactionRepository.save(transaction);
	}
	
	@Transactional
	public void deleteTransaction(
	        UUID id,
	        UUID userId) {

	    Transaction transaction = transactionRepository
	    		.findByIdAndUserId(id, userId);
	    
	    if (transaction == null) {
	    	throw new ResourceNotFoundException(
                    "Transaction not found");
	    }
		
	    transactionRepository.delete(transaction);
	}

}
