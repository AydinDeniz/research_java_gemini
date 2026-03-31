// OT Engine (Simplified - real OT is complex!)
package com.siemens.collaborative.documenteditor.service;

import com.siemens.collaborative.documenteditor.dto.Operation;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * Simplified Operational Transformation Engine.
 * A real OT implementation is significantly more complex and robust.
 * This provides a basic understanding of apply and transform concepts.
 *
 * For production, consider using a well-tested OT library or a CRDT approach.
 */
@Service
public class OTEngine {

    /**
     * Applies an operation to the given document content.
     * @param content The current document content.
     * @param op The operation to apply.
     * @return The new document content after applying the operation.
     */
    public String apply(String content, Operation op) {
        StringBuilder sb = new StringBuilder(content);
        switch (op.getType()) {
            case INSERT:
                if (op.getPosition() >= 0 && op.getPosition() <= sb.length()) {
                    sb.insert(op.getPosition(), op.getText());
                } else {
                    // Handle out of bounds, e.g., append or prepend
                    System.err.println("OTEngine: Insert position out of bounds. Op: " + op);
                    if (op.getPosition() < 0) sb.insert(0, op.getText());
                    else sb.append(op.getText());
                }
                break;
            case DELETE:
                if (op.getPosition() >= 0 && op.getPosition() + op.getLength() <= sb.length()) {
                    sb.delete(op.getPosition(), op.getPosition() + op.getLength());
                } else {
                    // Handle out of bounds, e.g., delete partial or nothing
                    System.err.println("OTEngine: Delete range out of bounds. Op: " + op);
                    int actualEnd = Math.min(op.getPosition() + op.getLength(), sb.length());
                    int actualStart = Math.min(op.getPosition(), sb.length());
                    if (actualStart < actualEnd) {
                        sb.delete(actualStart, actualEnd);
                    }
                }
                break;
            default:
                throw new IllegalArgumentException("Unknown operation type: " + op.getType());
        }
        return sb.toString();
    }

    /**
     * Transforms an operation 'op' against a 'concurrentOp'.
     * This is the heart of OT. It modifies 'op' so it can be applied correctly
     * after 'concurrentOp' has already been applied.
     *
     * This is a very basic, simplified transformation logic.
     * A full OT algorithm needs to handle all combinations of insert/delete transformations.
     *
     * @param op The operation to transform (from client).
     * @param concurrentOp The operation that has already been applied on the server.
     * @return The transformed operation.
     */
    public Operation transform(Operation op, Operation concurrentOp) {
        // This is a highly simplified transformation.
        // A robust OT algorithm requires careful handling of all 4 cases:
        // 1. Insert vs. Insert
        // 2. Insert vs. Delete
        // 3. Delete vs. Insert
        // 4. Delete vs. Delete

        // For simplicity, let's assume operations are simple character inserts/deletes
        // and primarily adjust positions.
        // This won't handle complex overlapping deletions or insertions perfectly.

        Operation transformedOp = new Operation(op.getType(), op.getPosition(), op.getText(), op.getLength(), op.getDocumentId(), op.getRevision(), op.getSenderSessionId());

        if (op.getType() == Operation.Type.INSERT) {
            if (concurrentOp.getType() == Operation.Type.INSERT) {
                // If concurrent insert happens before or at the same position, adjust our insert position
                if (concurrentOp.getPosition() <= transformedOp.getPosition()) {
                    transformedOp.setPosition(transformedOp.getPosition() + concurrentOp.getText().length());
                }
            } else if (concurrentOp.getType() == Operation.Type.DELETE) {
                // If concurrent delete happens before our insert, adjust our insert position
                if (concurrentOp.getPosition() <= transformedOp.getPosition()) {
                    transformedOp.setPosition(transformedOp.getPosition() - concurrentOp.getLength());
                    if (transformedOp.getPosition() < 0) transformedOp.setPosition(0); // Ensure non-negative
                }
            }
        } else if (op.getType() == Operation.Type.DELETE) {
            if (concurrentOp.getType() == Operation.Type.INSERT) {
                // If concurrent insert happens before our delete, adjust our delete position
                if (concurrentOp.getPosition() <= transformedOp.getPosition()) {
                    transformedOp.setPosition(transformedOp.getPosition() + concurrentOp.getText().length());
                }
            } else if (concurrentOp.getType() == Operation.Type.DELETE) {
                // This is the trickiest case for simple logic.
                // If concurrent delete overlaps or happens before, our delete needs careful adjustment.
                // For now, a very naive adjustment. A real OT would split/merge deletes.
                if (concurrentOp.getPosition() < transformedOp.getPosition()) {
                    transformedOp.setPosition(transformedOp.getPosition() - concurrentOp.getLength());
                    if (transformedOp.getPosition() < 0) transformedOp.setPosition(0);
                }
                // Also need to adjust length if deletes overlap
                // This simplified version doesn't handle length adjustments for overlapping deletes well.
            }
        }

        return transformedOp;
    }
}

// DocumentService.java
package com.siemens.collaborative.documenteditor.service;

import com.siemens.collaborative.documenteditor.dto.CreateDocumentRequest;
import com.siemens.collaborative.documenteditor.dto.DocumentDto;
import com.siemens.collaborative.documenteditor.dto.UpdateDocumentRequest;
import com.siemens.collaborative.documenteditor.model.*;
import com.siemens.collaborative.documenteditor.repository.DocumentPermissionRepository;
import com.siemens.collaborative.documenteditor.repository.DocumentRepository;
import com.siemens.collaborative.documenteditor.repository.DocumentVersionRepository;
import com.siemens.collaborative.documenteditor.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class DocumentService {

    private final DocumentRepository documentRepository;
    private final UserRepository userRepository; // For owner assignment
    private final DocumentPermissionRepository documentPermissionRepository;
    private final DocumentVersionRepository documentVersionRepository;

    public DocumentService(DocumentRepository documentRepository, UserRepository userRepository,
                           DocumentPermissionRepository documentPermissionRepository,
                           DocumentVersionRepository documentVersionRepository) {
        this.documentRepository = documentRepository;
        this.userRepository = userRepository;
        this.documentPermissionRepository = documentPermissionRepository;
        this.documentVersionRepository = documentVersionRepository;
    }

    public List<DocumentDto> getAllDocuments() {
        return documentRepository.findAll().stream()
                .map(this::convertToDto)
                .collect(Collectors.toList());
    }

    public Optional<DocumentDto> getDocumentById(Long id) {
        return documentRepository.findById(id).map(this::convertToDto);
    }

    @Transactional
    public DocumentDto createDocument(CreateDocumentRequest request, Long ownerId) {
        User owner = userRepository.findById(ownerId)
                .orElseThrow(() -> new IllegalArgumentException("Owner not found"));

        Document document = new Document();
        document.setTitle(request.getTitle());
        document.setContent(request.getInitialContent() != null ? request.getInitialContent() : "");
        document.setCurrentRevision(0L); // Start with revision 0
        document.setCreatedAt(LocalDateTime.now());
        document.setLastModifiedAt(LocalDateTime.now());
        document.setOwner(owner);
        document = documentRepository.save(document);

        // Grant owner permission
        documentPermissionRepository.save(new DocumentPermission(null, document, owner, PermissionType.OWNER));

        // Create initial version
        saveDocumentVersion(document, "Initial Version");

        return convertToDto(document);
    }

    @Transactional
    public Optional<DocumentDto> updateDocumentMetadata(Long id, UpdateDocumentRequest request) {
        return documentRepository.findById(id).map(document -> {
            document.setTitle(request.getTitle());
            document.setLastModifiedAt(LocalDateTime.now());
            return convertToDto(documentRepository.save(document));
        });
    }

    @Transactional
    public boolean deleteDocument(Long id) {
        if (documentRepository.existsById(id)) {
            // Delete associated permissions and versions first
            documentPermissionRepository.deleteAll(documentPermissionRepository.findByDocument(documentRepository.getOne(id)));
            documentVersionRepository.deleteAll(documentVersionRepository.findByDocumentOrderByRevisionNumberDesc(documentRepository.getOne(id)));
            documentRepository.deleteById(id);
            return true;
        }
        return false;
    }

    // --- Version Control ---
    @Transactional
    public void saveDocumentVersion(Document document, String description) {
        DocumentVersion version = new DocumentVersion();
        version.setDocument(document);
        version.setRevisionNumber(document.getCurrentRevision());
        version.setContent(document.getContent());
        version.setCreatedAt(LocalDateTime.now());
        version.setDescription(description);
        documentVersionRepository.save(version);
    }

    public List<DocumentVersion> getDocumentVersions(Long documentId) {
        Document document = documentRepository.findById(documentId)
                .orElseThrow(() -> new IllegalArgumentException("Document not found"));
        return documentVersionRepository.findByDocumentOrderByRevisionNumberDesc(document);
    }

    @Transactional
    public Optional<DocumentDto> restoreDocumentVersion(Long documentId, Long revisionNumber) {
        Document document = documentRepository.findById(documentId)
                .orElseThrow(() -> new IllegalArgumentException("Document not found"));
        DocumentVersion version = documentVersionRepository.findByDocumentAndRevisionNumber(document, revisionNumber)
                .orElseThrow(() -> new IllegalArgumentException("Version not found"));

        document.setContent(version.getContent());
        // When restoring, we might want to increment revision or reset it.
        // For simplicity, let's just update content and last modified.
        document.setLastModifiedAt(LocalDateTime.now());
        return Optional.of(convertToDto(documentRepository.save(document)));
    }

    // --- Permission Management (simplified) ---
    public boolean hasPermission(Long documentId, Long userId, PermissionType requiredType) {
        Document document = documentRepository.findById(documentId).orElse(null);
        User user = userRepository.findById(userId).orElse(null);

        if (document == null || user == null) return false;

        Optional<DocumentPermission> perm = documentPermissionRepository.findByDocumentAndUser(document, user);
        if (perm.isEmpty()) {
            return false; // No explicit permission
        }
        // A user with OWNER can do anything, EDIT can VIEW+EDIT, VIEW can only VIEW
        return perm.get().getPermissionType().ordinal() >= requiredType.ordinal();
    }

    private DocumentDto convertToDto(Document document) {
        return new DocumentDto(
                document.getId(),
                document.getTitle(),
                document.getContent(),
                document.getCurrentRevision(),
                document.getLastModifiedAt(),
                document.getOwner() != null ? document.getOwner().getUsername() : "N/A"
        );
    }
}


// CollaborationService.java (Manages WebSocket sessions and OT)
package com.siemens.collaborative.documenteditor.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.siemens.collaborative.documenteditor.dto.Operation;
import com.siemens.collaborative.documenteditor.model.Document;
import com.siemens.collaborative.documenteditor.repository.DocumentRepository;
import org.springframework.stereotype.Service;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Manages active document editing sessions via WebSockets and applies OT.
 */
@Service
public class CollaborationService {

    private final DocumentRepository documentRepository;
    private final OTEngine otEngine;
    private final ObjectMapper objectMapper;

    // Map to store active WebSocket sessions per document
    // documentId -> List of WebSocketSession
    private final Map<Long, List<WebSocketSession>> activeDocumentSessions = new ConcurrentHashMap<>();

    // Map to store operations that have been applied to the server's document
    // since the last client revision, used for transformation.
    // documentId -> List of Operations (applied in sequence)
    // This would ideally be persisted or managed more robustly for true fault tolerance.
    private final Map<Long, CopyOnWriteArrayList<Operation>> documentHistory = new ConcurrentHashMap<>();

    // Locks for each document to ensure atomic operations on content and revision
    private final Map<Long, Lock> documentLocks = new ConcurrentHashMap<>();

    public CollaborationService(DocumentRepository documentRepository, OTEngine otEngine, ObjectMapper objectMapper) {
        this.documentRepository = documentRepository;
        this.otEngine = otEngine;
        this.objectMapper = objectMapper;
    }

    public void addSession(Long documentId, WebSocketSession session) {
        activeDocumentSessions.computeIfAbsent(documentId, k -> new CopyOnWriteArrayList<>()).add(session);
        documentLocks.computeIfAbsent(documentId, k -> new ReentrantLock());
        documentHistory.computeIfAbsent(documentId, k -> new CopyOnWriteArrayList<>());
        System.out.println("Session " + session.getId() + " joined document " + documentId);
    }

    public void removeSession(Long documentId, WebSocketSession session) {
        List<WebSocketSession> sessions = activeDocumentSessions.get(documentId);
        if (sessions != null) {
            sessions.remove(session);
            if (sessions.isEmpty()) {
                activeDocumentSessions.remove(documentId);
                documentLocks.remove(documentId);
                documentHistory.remove(documentId); // Clear history if no one is editing
            }
        }
        System.out.println("Session " + session.getId() + " left document " + documentId);
    }

    /**
     * Processes an incoming operation from a client.
     * Applies OT and broadcasts the transformed operation.
     */
    public void processAndBroadcastOperation(Operation clientOp, String senderSessionId) {
        Long documentId = clientOp.getDocumentId();
        if (documentId == null) {
            System.err.println("Operation received without documentId: " + clientOp);
            return;
        }

        Lock documentLock = documentLocks.get(documentId);
        if (documentLock == null) {
            System.err.println("No lock found for document " + documentId + ". Document might not be active.");
            return;
        }

        documentLock.lock();
        try {
            Document document = documentRepository.findById(documentId)
                    .orElseThrow(() -> new IllegalArgumentException("Document not found: " + documentId));

            // 1. Get operations applied on server since client's base revision
            List<Operation> concurrentOperations = getConcurrentOperations(documentId, clientOp.getRevision());

            // 2. Transform client's operation against concurrent operations
            Operation transformedClientOp = clientOp;
            for (Operation concurrentOp : concurrentOperations) {
                transformedClientOp = otEngine.transform(transformedClientOp, concurrentOp);
            }

            // 3. Apply the transformed operation to the server's authoritative document content
            String newContent = otEngine.apply(document.getContent(), transformedClientOp);
            document.setContent(newContent);
            document.setCurrentRevision(document.getCurrentRevision() + 1);
            document.setLastModifiedAt(LocalDateTime.now());
            documentRepository.save(document); // Persist updated content and revision

            // 4. Add the applied operation to the document's history for future transformations
            // It's crucial to store the operation *after* it has been transformed and applied to the server's state.
            // The revision of this stored operation should be the new current revision of the document.
            Operation serverAppliedOp = new Operation(
                transformedClientOp.getType(),
                transformedClientOp.getPosition(),
                transformedClientOp.getText(),
                transformedClientOp.getLength(),
                transformedClientOp.getDocumentId(),
                document.getCurrentRevision(), // Store with the new revision
                transformedClientOp.getSenderSessionId() // Keep sender info for logging/debugging
            );
            documentHistory.get(documentId).add(serverAppliedOp);


            // 5. Broadcast the server-applied operation to all connected clients
            // The revision in the broadcasted operation should be the server's new revision.
            // Clients will apply this operation and update their local revision to match.
            serverAppliedOp.setRevision(document.getCurrentRevision()); // Ensure clients get the correct new revision
            broadcastOperation(documentId, serverAppliedOp, senderSessionId);

        } catch (Exception e) {
            System.err.println("Error processing operation for document " + documentId + ": " + e.getMessage());
            e.printStackTrace();
            // In a real app, send error back to client or handle recovery
        } finally {
            documentLock.unlock();
        }
    }

    /**
     * Retrieves operations from the document history that occurred after the client's base revision.
     */
    private List<Operation> getConcurrentOperations(Long documentId, Long clientBaseRevision) {
        CopyOnWriteArrayList<Operation> history = documentHistory.get(documentId);
        if (history == null || history.isEmpty()) {
            return Collections.emptyList();
        }
        // Filter operations that have a revision greater than the client's base revision
        // and sort them by revision number to ensure correct transformation order.
        return history.stream()
                .filter(op -> op.getRevision() > clientBaseRevision)
                .sorted((op1, op2) -> op1.getRevision().compareTo(op2.getRevision()))
                .collect(Collectors.toList());
    }


    /**
     * Sends an operation to all clients connected to a specific document,
     * excluding the original sender.
     */
    private void broadcastOperation(Long documentId, Operation op, String senderSessionId) {
        List<WebSocketSession> sessions = activeDocumentSessions.get(documentId);
        if (sessions != null) {
            TextMessage message;
            try {
                message = new TextMessage(objectMapper.writeValueAsString(op));
            } catch (IOException e) {
                System.err.println("Failed to serialize operation for broadcast: " + e.getMessage());
                return;
            }

            for (WebSocketSession session : sessions) {
                if (!session.getId().equals(senderSessionId) && session.isOpen()) {
                    try {
                        session.sendMessage(message);
                    } catch (IOException e) {
                        System.err.println("Failed to send message to session " + session.getId() + ": " + e.getMessage());
                        // Consider removing broken session
                    }
                }
            }
        }
    }
}

// UserService.java (Basic User Management - no authentication yet)
package com.siemens.collaborative.documenteditor.service;

import com.siemens.collaborative.documenteditor.model.Role;
import com.siemens.collaborative.documenteditor.model.User;
import com.siemens.collaborative.documenteditor.repository.UserRepository;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.Optional;

@Service
public class UserService {
    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public Optional<User> findByUsername(String username) {
        return userRepository.findByUsername(username);
    }

    public User registerNewUser(String username, String password) {
        if (userRepository.findByUsername(username).isPresent()) {
            throw new IllegalArgumentException("Username already exists");
        }
        User newUser = new User();
        newUser.setUsername(username);
        newUser.setPasswordHash(password); // In production: hash this password!
        newUser.setRoles(Collections.singleton(Role.USER));
        return userRepository.save(newUser);
    }

    public Optional<User> getUserById(Long userId) {
        return userRepository.findById(userId);
    }
}

// CommentService.java
package com.siemens.collaborative.documenteditor.service;

import com.siemens.collaborative.documenteditor.dto.CommentDto;
import com.siemens.collaborative.documenteditor.model.Comment;
import com.siemens.collaborative.documenteditor.model.Document;
import com.siemens.collaborative.documenteditor.model.User;
import com.siemens.collaborative.documenteditor.repository.CommentRepository;
import com.siemens.collaborative.documenteditor.repository.DocumentRepository;
import com.siemens.collaborative.documenteditor.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class CommentService {
    private final CommentRepository commentRepository;
    private final DocumentRepository documentRepository;
    private final UserRepository userRepository;

    public CommentService(CommentRepository commentRepository, DocumentRepository documentRepository, UserRepository userRepository) {
        this.commentRepository = commentRepository;
        this.documentRepository = documentRepository;
        this.userRepository = userRepository;
    }

    public List<CommentDto> getCommentsForDocument(Long documentId) {
        Document document = documentRepository.findById(documentId)
                .orElseThrow(() -> new IllegalArgumentException("Document not found"));
        return commentRepository.findByDocument(document).stream()
                .map(this::convertToDto)
                .collect(Collectors.toList());
    }

    @Transactional
    public CommentDto addComment(Long documentId, Long userId, String text, Integer startOffset, Integer endOffset) {
        Document document = documentRepository.findById(documentId)
                .orElseThrow(() -> new IllegalArgumentException("Document not found"));
        User author = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Author not found"));

        Comment comment = new Comment();
        comment.setDocument(document);
        comment.setAuthor(author);
        comment.setText(text);
        comment.setCreatedAt(LocalDateTime.now());
        comment.setStartOffset(startOffset);
        comment.setEndOffset(endOffset);

        return convertToDto(commentRepository.save(comment));
    }

    @Transactional
    public boolean deleteComment(Long commentId) {
        if (commentRepository.existsById(commentId)) {
            commentRepository.deleteById(commentId);
            return true;
        }
        return false;
    }

    private CommentDto convertToDto(Comment comment) {
        CommentDto dto = new CommentDto();
        dto.setId(comment.getId());
        dto.setDocumentId(comment.getDocument().getId());
        dto.setAuthorUsername(comment.getAuthor().getUsername());
        dto.setText(comment.getText());
        dto.setCreatedAt(comment.getCreatedAt());
        dto.setStartOffset(comment.getStartOffset());
        dto.setEndOffset(comment.getEndOffset());
        return dto;
    }
}