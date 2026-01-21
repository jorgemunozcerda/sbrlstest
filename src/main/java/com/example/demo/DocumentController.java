package com.example.demo;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/documents")
public class DocumentController {

    private final RLSConnectionManager rlsManager;
    private final DocumentRepository documentRepository;

    public DocumentController(RLSConnectionManager rlsManager, DocumentRepository documentRepository) {
        this.rlsManager = rlsManager;
        this.documentRepository = documentRepository;
    }

    /**
     * CREATE - Insert a new document using repository
     */
    @PostMapping
    public ResponseEntity<Document> createDocument(HttpServletRequest request,
                                                   @RequestBody Document document) {
        Long userId = (Long) request.getAttribute("userId");
        
        // Force the user_id to match JWT user (prevent privilege escalation)
        document.setUserId(userId);
        
        return rlsManager.executeWithRLSContext(userId, () -> {
            Document saved = documentRepository.save(document);
            return ResponseEntity.status(HttpStatus.CREATED).body(saved);
        });
    }

    /**
     * READ - Get all documents (filtered by RLS to current user)
     */
    @GetMapping
    public ResponseEntity<Iterable<Document>> getAllDocuments(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        
        return rlsManager.executeWithRLSContext(userId, () -> {
            Iterable<Document> documents = documentRepository.findAll();
            return ResponseEntity.ok(documents);
        });
    }

    /**
     * READ - Get single document by ID (RLS ensures user owns it)
     */
    @GetMapping("/{id}")
    public ResponseEntity<Map<String, Object>> getDocumentById(HttpServletRequest request,
                                                                @PathVariable Long id) {
        Long userId = (Long) request.getAttribute("userId");
        
        return rlsManager.executeWithRLSContext(userId, () -> {
            return documentRepository.findById(id)
                    .<ResponseEntity<Map<String, Object>>>map(doc -> {
                        Map<String, Object> response = new HashMap<>();
                        response.put("document", doc);
                        return ResponseEntity.ok(response);
                    })
                    .orElseGet(() -> {
                        Map<String, Object> error = new HashMap<>();
                        error.put("error", "Document not found or access denied");
                        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(error);
                    });
        });
    }

    /**
     * UPDATE - Update existing document (RLS ensures user owns it)
     */
    @PutMapping("/{id}")
    public ResponseEntity<Map<String, Object>> updateDocument(HttpServletRequest request,
                                                               @PathVariable Long id,
                                                               @RequestBody Document updatedDocument) {
        Long userId = (Long) request.getAttribute("userId");
        
        return rlsManager.executeWithRLSContext(userId, () -> {
            return documentRepository.findById(id)
                    .<ResponseEntity<Map<String, Object>>>map(existingDoc -> {
                        // Update fields
                        existingDoc.setTitle(updatedDocument.getTitle());
                        existingDoc.setContent(updatedDocument.getContent());
                        // Don't allow changing user_id
                        
                        Document saved = documentRepository.save(existingDoc);
                        Map<String, Object> response = new HashMap<>();
                        response.put("document", saved);
                        return ResponseEntity.ok(response);
                    })
                    .orElseGet(() -> {
                        Map<String, Object> error = new HashMap<>();
                        error.put("error", "Document not found or access denied");
                        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(error);
                    });
        });
    }

    /**
     * DELETE - Delete document (RLS ensures user owns it)
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, Object>> deleteDocument(HttpServletRequest request,
                                                               @PathVariable Long id) {
        Long userId = (Long) request.getAttribute("userId");
        
        return rlsManager.executeWithRLSContext(userId, () -> {
            return documentRepository.findById(id)
                    .<ResponseEntity<Map<String, Object>>>map(doc -> {
                        documentRepository.deleteById(id);
                        Map<String, Object> response = new HashMap<>();
                        response.put("success", true);
                        response.put("message", "Document deleted");
                        response.put("id", id);
                        return ResponseEntity.ok(response);
                    })
                    .orElseGet(() -> {
                        Map<String, Object> error = new HashMap<>();
                        error.put("error", "Document not found or access denied");
                        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(error);
                    });
        });
    }
}
