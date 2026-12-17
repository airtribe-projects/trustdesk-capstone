package com.trustdesk.service;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.trustdesk.domain.Customer;
import com.trustdesk.domain.KbDocument;
import com.trustdesk.domain.Order;
import com.trustdesk.domain.Ticket;
import com.trustdesk.domain.ToolCatalogEntry;
import com.trustdesk.repository.CustomerRepository;
import com.trustdesk.repository.KbDocumentRepository;
import com.trustdesk.repository.OrderRepository;
import com.trustdesk.repository.TicketRepository;
import com.trustdesk.repository.ToolCatalogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true", matchIfMissing = true)
public class DataLoaderService implements ApplicationRunner {

    private static final Logger LOGGER = LoggerFactory.getLogger(DataLoaderService.class);
    private static final Pattern FRONT_MATTER_FIELD = Pattern.compile("^([^:]+):\\s*(.*)$");

    private final ObjectMapper objectMapper;
    private final CustomerRepository customerRepository;
    private final OrderRepository orderRepository;
    private final TicketRepository ticketRepository;
    private final TicketMessageService ticketMessageService;
    private final ToolCatalogRepository toolCatalogRepository;
    private final KbDocumentRepository kbDocumentRepository;
    private final KnowledgeRetrievalService knowledgeRetrievalService;
    private final Path dataDirectory;
    private final boolean extendedSeedEnabled;

    public DataLoaderService(ObjectMapper objectMapper,
                             CustomerRepository customerRepository,
                             OrderRepository orderRepository,
                             TicketRepository ticketRepository,
                             TicketMessageService ticketMessageService,
                             ToolCatalogRepository toolCatalogRepository,
                             KbDocumentRepository kbDocumentRepository,
                             KnowledgeRetrievalService knowledgeRetrievalService,
                             @Value("${app.data.dir:../data}") String dataDirectory,
                             @Value("${trustdesk.seed.extended-enabled:true}") boolean extendedSeedEnabled) {
        this.objectMapper = objectMapper;
        this.customerRepository = customerRepository;
        this.orderRepository = orderRepository;
        this.ticketRepository = ticketRepository;
        this.ticketMessageService = ticketMessageService;
        this.toolCatalogRepository = toolCatalogRepository;
        this.kbDocumentRepository = kbDocumentRepository;
        this.knowledgeRetrievalService = knowledgeRetrievalService;
        this.dataDirectory = Path.of(dataDirectory).toAbsolutePath().normalize();
        this.extendedSeedEnabled = extendedSeedEnabled;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!Files.isDirectory(dataDirectory)) {
            throw new IllegalStateException("Configured seed data directory does not exist: " + dataDirectory);
        }

        List<Customer> customers = readJsonArray("customers.json", node -> new Customer(
                requiredText(node, "customer_id"),
                requiredText(node, "name"),
                requiredText(node, "email"),
                requiredText(node, "tier"),
                requiredText(node, "country"),
                LocalDate.parse(requiredText(node, "created_at")),
                requiredBoolean(node, "verified"),
                requiredNode(node, "tags")));
        Map<String, Customer> customersById = saveAndIndex(customers, Customer::getCustomerId, customerRepository);

        List<Order> orders = readJsonArray("orders.json", node -> new Order(
                requiredText(node, "order_id"),
                requiredReference(customersById, requiredText(node, "customer_id"), "customer"),
                requiredText(node, "status"),
                LocalDate.parse(requiredText(node, "placed_at")),
                optionalDate(node, "delivered_at"),
                optionalDate(node, "eligible_return_until"),
                requiredDecimal(node, "total"),
                requiredText(node, "currency"),
                requiredText(node, "payment_status"),
                optionalText(node, "tracking_number"),
                requiredNode(node, "items")));
        Map<String, Order> ordersById = saveAndIndex(orders, Order::getOrderId, orderRepository);

        List<Ticket> tickets = readJsonArray("tickets.json", node -> new Ticket(
                requiredText(node, "ticket_id"),
                requiredReference(customersById, requiredText(node, "customer_id"), "customer"),
                optionalText(node, "order_id") == null
                        ? null
                        : requiredReference(ordersById, requiredText(node, "order_id"), "order"),
                requiredText(node, "channel"),
                requiredText(node, "subject"),
                requiredText(node, "body"),
                OffsetDateTime.parse(requiredText(node, "created_at")),
                requiredText(node, "status"),
                null,
                null,
                null,
                false,
                null));
        List<Ticket> savedTickets = saveAndIndex(tickets, Ticket::getTicketId, ticketRepository)
                .values().stream().toList();
        savedTickets.forEach(ticketMessageService::ensureInitialMessage);
        if (extendedSeedEnabled) {
            loadExtendedDemoData(customersById, ordersById);
        }

        List<ToolCatalogEntry> tools = readJsonArray("tool_actions.json", node -> new ToolCatalogEntry(
                requiredText(node, "tool_name"),
                requiredText(node, "description"),
                requiredText(node, "risk_level"),
                requiredBoolean(node, "requires_human_approval"),
                requiredNode(node, "allowed_categories"),
                requiredNode(node, "required_fields"),
                optionalDecimal(node, "max_amount_inr")));
        saveAndIndex(tools, ToolCatalogEntry::getToolName, toolCatalogRepository);

        List<KbDocument> documents = readKnowledgeDocuments();
        Map<String, KbDocument> existingDocuments = new LinkedHashMap<>();
        kbDocumentRepository.findAllById(documents.stream().map(KbDocument::getDocId).toList())
                .forEach(document -> existingDocuments.put(document.getDocId(), document));
        saveAndIndex(documents, KbDocument::getDocId, kbDocumentRepository);
        for (KbDocument document : documents) {
            KbDocument existing = existingDocuments.get(document.getDocId());
            boolean documentChanged = existing == null
                    || !existing.getTitle().equals(document.getTitle())
                    || !existing.getContent().equals(document.getContent());
            if (documentChanged || !kbDocumentRepository.hasEmbedding(document.getDocId())) {
                knowledgeRetrievalService.indexDocument(document);
            }
        }

        LOGGER.info("Seed data upsert complete: customers={}, orders={}, tickets={}, tools={}, kbDocuments={}",
                customers.size(), orders.size(), tickets.size(), tools.size(), documents.size());
    }

    private void loadExtendedDemoData(Map<String, Customer> customersById, Map<String, Order> ordersById) {
        Path path = dataDirectory.resolve("extended_demo_data.json");
        if (!Files.isRegularFile(path)) {
            LOGGER.info("Extended demo seed is enabled but {} is not present; skipping", path);
            return;
        }

        JsonNode root;
        try {
            root = objectMapper.readTree(path.toFile());
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to read extended demo seed file: " + path, exception);
        }
        if (root == null || !root.isObject()) {
            throw new IllegalStateException("Extended demo seed file must contain a JSON object: " + path);
        }

        List<Customer> customers = readExtendedArray(root, "customers", node -> new Customer(
                requiredText(node, "customer_id"),
                requiredText(node, "name"),
                requiredText(node, "email"),
                requiredText(node, "tier"),
                requiredText(node, "country"),
                LocalDate.parse(requiredText(node, "created_at")),
                requiredBoolean(node, "verified"),
                requiredNode(node, "tags")));
        customersById.putAll(saveAndIndex(customers, Customer::getCustomerId, customerRepository));

        List<Order> orders = readExtendedArray(root, "orders", node -> new Order(
                requiredText(node, "order_id"),
                requiredReference(customersById, requiredText(node, "customer_id"), "customer"),
                requiredText(node, "status"),
                LocalDate.parse(requiredText(node, "placed_at")),
                optionalDate(node, "delivered_at"),
                optionalDate(node, "eligible_return_until"),
                requiredDecimal(node, "total"),
                requiredText(node, "currency"),
                requiredText(node, "payment_status"),
                optionalText(node, "tracking_number"),
                requiredNode(node, "items")));
        ordersById.putAll(saveAndIndex(orders, Order::getOrderId, orderRepository));

        List<Ticket> tickets = readExtendedArray(root, "tickets", node -> new Ticket(
                requiredText(node, "ticket_id"),
                requiredReference(customersById, requiredText(node, "customer_id"), "customer"),
                optionalText(node, "order_id") == null
                        ? null
                        : requiredReference(ordersById, requiredText(node, "order_id"), "order"),
                requiredText(node, "channel"),
                requiredText(node, "subject"),
                requiredText(node, "body"),
                OffsetDateTime.parse(requiredText(node, "created_at")),
                requiredText(node, "status"),
                null,
                null,
                null,
                false,
                null));
        List<Ticket> savedTickets = saveAndIndex(tickets, Ticket::getTicketId, ticketRepository)
                .values().stream().toList();
        savedTickets.forEach(ticketMessageService::ensureInitialMessage);
        LOGGER.info("Extended demo seed upsert complete: customers={}, orders={}, tickets={}",
                customers.size(), orders.size(), tickets.size());
    }

    private <T> List<T> readExtendedArray(JsonNode root, String field, JsonNodeMapper<T> mapper) {
        JsonNode recordsNode = root.get(field);
        if (recordsNode == null || !recordsNode.isArray()) {
            throw new IllegalStateException("Extended demo seed field must be a JSON array: " + field);
        }
        List<T> records = new ArrayList<>();
        for (JsonNode node : recordsNode) {
            records.add(mapper.map(node));
        }
        return records;
    }

    private List<KbDocument> readKnowledgeDocuments() {
        Path knowledgeBaseDirectory = dataDirectory.resolve("knowledge_base");
        if (!Files.isDirectory(knowledgeBaseDirectory)) {
            throw new IllegalStateException("Knowledge-base directory does not exist: " + knowledgeBaseDirectory);
        }

        try (Stream<Path> paths = Files.list(knowledgeBaseDirectory)) {
            return paths.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().toLowerCase().endsWith(".md"))
                    .sorted()
                    .map(this::readKnowledgeDocument)
                    .toList();
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to read knowledge-base documents from "
                    + knowledgeBaseDirectory, exception);
        }
    }

    private KbDocument readKnowledgeDocument(Path path) {
        try {
            String content = Files.readString(path);
            String docId = null;
            String title = null;
            ObjectNode metadata = objectMapper.createObjectNode();

            for (String line : content.lines().toList()) {
                if (title == null && line.startsWith("# ")) {
                    title = line.substring(2).trim();
                }
                Matcher matcher = FRONT_MATTER_FIELD.matcher(line);
                if (matcher.matches()) {
                    String fieldName = matcher.group(1).trim();
                    String fieldValue = matcher.group(2).trim();
                    if ("Doc ID".equals(fieldName)) {
                        docId = fieldValue;
                    } else if ("Audience".equals(fieldName)) {
                        metadata.put("audience", fieldValue);
                    } else if ("Version".equals(fieldName)) {
                        metadata.put("version", fieldValue);
                    }
                }
            }

            if (docId == null || docId.isBlank()) {
                throw new IllegalStateException("Knowledge-base document is missing its exact Doc ID: " + path);
            }
            if (title == null || title.isBlank()) {
                throw new IllegalStateException("Knowledge-base document is missing its title: " + path);
            }
            String sourcePath = "knowledge_base/" + path.getFileName();
            return new KbDocument(docId, title, content, sourcePath, metadata);
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to read knowledge-base document: " + path, exception);
        }
    }

    private <T> List<T> readJsonArray(String fileName, JsonNodeMapper<T> mapper) {
        Path path = dataDirectory.resolve(fileName);
        try {
            JsonNode root = objectMapper.readTree(path.toFile());
            if (!root.isArray()) {
                throw new IllegalStateException("Seed file must contain a JSON array: " + path);
            }
            List<T> records = new ArrayList<>();
            for (JsonNode node : root) {
                records.add(mapper.map(node));
            }
            return records;
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to read seed file: " + path, exception);
        }
    }

    private <T, ID> Map<ID, T> saveAndIndex(List<T> records, IdExtractor<T, ID> idExtractor,
                                             org.springframework.data.jpa.repository.JpaRepository<T, ID> repository) {
        Map<ID, T> indexedRecords = new LinkedHashMap<>();
        for (T record : records) {
            ID id = idExtractor.getId(record);
            if (indexedRecords.putIfAbsent(id, record) != null) {
                throw new IllegalStateException("Duplicate seed record ID: " + id);
            }
        }
        List<T> savedRecords = repository.saveAll(records);
        Map<ID, T> savedById = new LinkedHashMap<>();
        for (T record : savedRecords) {
            savedById.put(idExtractor.getId(record), record);
        }
        return savedById;
    }

    private String requiredText(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull() || !value.isValueNode() || value.asText().isBlank()) {
            throw new IllegalStateException("Missing or invalid required seed field: " + field);
        }
        return value.asText();
    }

    private String optionalText(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : value.asText();
    }

    private boolean requiredBoolean(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || !value.isBoolean()) {
            throw new IllegalStateException("Missing or invalid boolean seed field: " + field);
        }
        return value.booleanValue();
    }

    private JsonNode requiredNode(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            throw new IllegalStateException("Missing required seed field: " + field);
        }
        return value;
    }

    private BigDecimal requiredDecimal(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || !value.isNumber()) {
            throw new IllegalStateException("Missing or invalid decimal seed field: " + field);
        }
        return value.decimalValue();
    }

    private BigDecimal optionalDecimal(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return null;
        }
        if (!value.isNumber()) {
            throw new IllegalStateException("Invalid decimal seed field: " + field);
        }
        return value.decimalValue();
    }

    private LocalDate optionalDate(JsonNode node, String field) {
        String value = optionalText(node, field);
        return value == null ? null : LocalDate.parse(value);
    }

    private <T> T requiredReference(Map<String, T> references, String id, String type) {
        T reference = references.get(id);
        if (reference == null) {
            throw new IllegalStateException("Seed record references unknown " + type + " ID: " + id);
        }
        return reference;
    }

    @FunctionalInterface
    private interface JsonNodeMapper<T> {
        T map(JsonNode node);
    }

    @FunctionalInterface
    private interface IdExtractor<T, ID> {
        ID getId(T value);
    }
}
