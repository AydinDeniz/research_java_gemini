import java.util.*;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// --- 1. Custom Exceptions ---
class DatabaseException extends RuntimeException {
    public DatabaseException(String message) { super(message); }
    public DatabaseException(String message, Throwable cause) { super(message, cause); }
}

class TableNotFoundException extends DatabaseException {
    public TableNotFoundException(String tableName) { super("Table '" + tableName + "' not found."); }
}

class ColumnNotFoundException extends DatabaseException {
    public ColumnNotFoundException(String columnName, String tableName) { super("Column '" + columnName + "' not found in table '" + tableName + "'."); }
}

class DuplicateKeyException extends DatabaseException {
    public DuplicateKeyException(String message) { super(message); }
}

class TransactionException extends DatabaseException {
    public TransactionException(String message) { super(message); }
}

// --- 2. DataType Enum ---
enum DataType {
    STRING(String.class),
    INTEGER(Integer.class),
    DOUBLE(Double.class),
    BOOLEAN(Boolean.class);

    private final Class<?> javaType;

    DataType(Class<?> javaType) {
        this.javaType = javaType;
    }

    public Class<?> getJavaType() {
        return javaType;
    }

    public Object parse(String value) {
        if (value == null) return null;
        try {
            switch (this) {
                case STRING: return value;
                case INTEGER: return Integer.parseInt(value);
                case DOUBLE: return Double.parseDouble(value);
                case BOOLEAN: return Boolean.parseBoolean(value);
                default: throw new DatabaseException("Unsupported data type: " + this);
            }
        } catch (NumberFormatException e) {
            throw new DatabaseException("Invalid format for type " + this + ": " + value, e);
        }
    }
}

// --- 3. Column & TableSchema ---
class Column {
    private final String name;
    private final DataType type;
    private final boolean isPrimaryKey;
    private final boolean isNullable; // For simplicity, all columns are nullable unless PK

    public Column(String name, DataType type, boolean isPrimaryKey) {
        this.name = name;
        this.type = type;
        this.isPrimaryKey = isPrimaryKey;
        this.isNullable = !isPrimaryKey; // PKs are not nullable
    }

    public String getName() { return name; }
    public DataType getType() { return type; }
    public boolean isPrimaryKey() { return isPrimaryKey; }
    public boolean isNullable() { return isNullable; }

    @Override
    public String toString() {
        return name + " " + type.name() + (isPrimaryKey ? " PRIMARY KEY" : "");
    }
}

class TableSchema {
    private final List<Column> columns;
    private final Map<String, Column> columnMap;
    private Column primaryKeyColumn;

    public TableSchema(List<Column> columns) {
        this.columns = Collections.unmodifiableList(new ArrayList<>(columns));
        this.columnMap = new HashMap<>();
        for (Column col : columns) {
            if (columnMap.containsKey(col.getName())) {
                throw new DatabaseException("Duplicate column name in schema: " + col.getName());
            }
            columnMap.put(col.getName(), col);
            if (col.isPrimaryKey()) {
                if (primaryKeyColumn != null) {
                    throw new DatabaseException("Multiple primary key columns defined.");
                }
                primaryKeyColumn = col;
            }
        }
    }

    public List<Column> getColumns() { return columns; }
    public Column getColumn(String name) { return columnMap.get(name); }
    public Column getPrimaryKeyColumn() { return primaryKeyColumn; }
    public int getColumnIndex(String columnName) {
        for (int i = 0; i < columns.size(); i++) {
            if (columns.get(i).getName().equalsIgnoreCase(columnName)) {
                return i;
            }
        }
        return -1;
    }
}

// --- 4. Row ---
class Row {
    private final UUID id; // Internal unique ID for the row
    private final Map<String, Object> values; // Column Name -> Value

    public Row(Map<String, Object> values) {
        this.id = UUID.randomUUID();
        this.values = new HashMap<>(values);
    }

    // Constructor for cloning a row (useful for transactions)
    public Row(Row other) {
        this.id = other.id; // Keep the same ID for updates/deletes
        this.values = new HashMap<>(other.values);
    }

    public UUID getId() { return id; }
    public Object getValue(String columnName) { return values.get(columnName); }
    public void setValue(String columnName, Object value) { values.put(columnName, value); }
    public Map<String, Object> getValues() { return Collections.unmodifiableMap(values); }

    @Override
    public String toString() {
        return "Row{" + values + '}';
    }
}

// --- 5. Index ---
class Index {
    private final String columnName;
    private final Map<Object, List<Row>> indexMap; // Indexed Value -> List of Rows

    public Index(String columnName) {
        this.columnName = columnName;
        this.indexMap = new HashMap<>();
    }

    public String getColumnName() { return columnName; }

    public void add(Row row) {
        Object value = row.getValue(columnName);
        if (value != null) {
            indexMap.computeIfAbsent(value, k -> new ArrayList<>()).add(row);
        }
    }

    public void remove(Row row) {
        Object value = row.getValue(columnName);
        if (value != null) {
            List<Row> rows = indexMap.get(value);
            if (rows != null) {
                rows.remove(row);
                if (rows.isEmpty()) {
                    indexMap.remove(value);
                }
            }
        }
    }

    public List<Row> get(Object value) {
        return indexMap.getOrDefault(value, Collections.emptyList());
    }

    public boolean contains(Object value) {
        return indexMap.containsKey(value);
    }
}

// --- 6. Table ---
class Table {
    private final String name;
    private final TableSchema schema;
    private final Map<UUID, Row> rows; // Internal storage: Row ID -> Row
    private final Map<String, Index> indexes; // Column Name -> Index

    public Table(String name, TableSchema schema) {
        this.name = name;
        this.schema = schema;
        this.rows = new HashMap<>();
        this.indexes = new HashMap<>();

        // Automatically index primary key
        if (schema.getPrimaryKeyColumn() != null) {
            createIndex(schema.getPrimaryKeyColumn().getName());
        }
    }

    public String getName() { return name; }
    public TableSchema getSchema() { return schema; }

    public void createIndex(String columnName) {
        if (indexes.containsKey(columnName)) {
            throw new DatabaseException("Index already exists on column '" + columnName + "'.");
        }
        if (schema.getColumn(columnName) == null) {
            throw new ColumnNotFoundException(columnName, name);
        }

        Index newIndex = new Index(columnName);
        for (Row row : rows.values()) {
            newIndex.add(row);
        }
        indexes.put(columnName, newIndex);
        System.out.println("Index created on table '" + name + "', column '" + columnName + "'.");
    }

    public void dropIndex(String columnName) {
        if (!indexes.containsKey(columnName)) {
            throw new DatabaseException("No index found on column '" + columnName + "'.");
        }
        indexes.remove(columnName);
        System.out.println("Index dropped from table '" + name + "', column '" + columnName + "'.");
    }

    // --- Data Manipulation (Internal, used by Transaction) ---

    // Inserts a new row. Handles PK uniqueness and indexing.
    public void insertRow(Row newRow) {
        // Validate primary key uniqueness
        Column pkCol = schema.getPrimaryKeyColumn();
        if (pkCol != null) {
            Object pkValue = newRow.getValue(pkCol.getName());
            if (pkValue != null && indexes.get(pkCol.getName()).contains(pkValue)) {
                throw new DuplicateKeyException("Primary key violation: Value '" + pkValue + "' already exists for column '" + pkCol.getName() + "'.");
            }
        }

        rows.put(newRow.getId(), newRow);
        for (Index index : indexes.values()) {
            index.add(newRow);
        }
    }

    // Updates an existing row. Handles indexing.
    public void updateRow(UUID rowId, Map<String, Object> updates) {
        Row existingRow = rows.get(rowId);
        if (existingRow == null) {
            throw new DatabaseException("Row with ID " + rowId + " not found for update.");
        }

        // Before updating, remove from indexes based on old values
        for (Index index : indexes.values()) {
            index.remove(existingRow);
        }

        // Apply updates
        for (Map.Entry<String, Object> entry : updates.entrySet()) {
            String colName = entry.getKey();
            Column column = schema.getColumn(colName);
            if (column == null) {
                throw new ColumnNotFoundException(colName, name);
            }
            // Basic type validation
            if (entry.getValue() != null && !column.getType().getJavaType().isInstance(entry.getValue())) {
                throw new DatabaseException("Type mismatch for column '" + colName + "'. Expected " + column.getType() + ", got " + entry.getValue().getClass().getSimpleName());
            }
            existingRow.setValue(colName, entry.getValue());
        }

        // After updating, add back to indexes based on new values
        for (Index index : indexes.values()) {
            index.add(existingRow);
        }
    }

    // Deletes a row. Handles indexing.
    public void deleteRow(UUID rowId) {
        Row removedRow = rows.remove(rowId);
        if (removedRow == null) {
            throw new DatabaseException("Row with ID " + rowId + " not found for deletion.");
        }
        for (Index index : indexes.values()) {
            index.remove(removedRow);
        }
    }

    // --- Querying ---

    // Selects rows based on a filter and returns specified columns
    public List<Map<String, Object>> selectRows(Predicate<Row> filter, List<String> selectColumns) {
        List<Map<String, Object>> results = new ArrayList<>();
        for (Row row : rows.values()) {
            if (filter.test(row)) {
                Map<String, Object> rowResult = new HashMap<>();
                for (String colName : selectColumns) {
                    rowResult.put(colName, row.getValue(colName));
                }
                results.add(rowResult);
            }
        }
        return results;
    }

    // Returns a list of rows matching a specific column value using an index
    public List<Row> getRowsByIndex(String columnName, Object value) {
        Index index = indexes.get(columnName);
        if (index == null) {
            return Collections.emptyList(); // No index, fallback to full scan or throw error
        }
        return index.get(value);
    }

    // Returns all rows in the table (for full scans or iteration)
    public Collection<Row> getAllRows() {
        return Collections.unmodifiableCollection(rows.values());
    }
}

// --- 7. Transaction ---
class Transaction {
    private final UUID transactionId;
    private final Database database; // Reference to the main database
    private boolean isActive;

    // Staged changes:
    // Table Name -> List of New Rows
    private final Map<String, List<Row>> stagedInserts;
    // Table Name -> Row ID -> Column Name -> New Value
    private final Map<String, Map<UUID, Map<String, Object>>> stagedUpdates;
    // Table Name -> List of Row IDs to Delete
    private final Map<String, List<UUID>> stagedDeletes;

    // Snapshot of original rows for rollback/consistency checks
    // Table Name -> Row ID -> Original Row (before update/delete)
    private final Map<String, Map<UUID, Row>> originalRowsSnapshot;

    public Transaction(Database database) {
        this.transactionId = UUID.randomUUID();
        this.database = database;
        this.isActive = true;
        this.stagedInserts = new HashMap<>();
        this.stagedUpdates = new HashMap<>();
        this.stagedDeletes = new HashMap<>();
        this.originalRowsSnapshot = new HashMap<>();
    }

    public UUID getId() { return transactionId; }
    public boolean isActive() { return isActive; }

    public void stageInsert(String tableName, List<Object> values) {
        if (!isActive) throw new TransactionException("Transaction is not active.");
        Table table = database.getTable(tableName); // Get table from main database to validate schema
        if (table == null) throw new TableNotFoundException(tableName);

        Map<String, Object> rowValues = new HashMap<>();
        List<Column> columns = table.getSchema().getColumns();
        if (values.size() != columns.size()) {
            throw new DatabaseException("Number of values does not match number of columns for table '" + tableName + "'.");
        }
        for (int i = 0; i < columns.size(); i++) {
            Column col = columns.get(i);
            Object value = values.get(i);
            if (value != null && !col.getType().getJavaType().isInstance(value)) {
                throw new DatabaseException("Type mismatch for column '" + col.getName() + "'. Expected " + col.getType() + ", got " + value.getClass().getSimpleName());
            }
            rowValues.put(col.getName(), value);
        }
        stagedInserts.computeIfAbsent(tableName, k -> new ArrayList<>()).add(new Row(rowValues));
    }

    public void stageUpdate(String tableName, UUID rowId, Map<String, Object> updates) {
        if (!isActive) throw new TransactionException("Transaction is not active.");
        Table table = database.getTable(tableName);
        if (table == null) throw new TableNotFoundException(tableName);

        // Store original row for rollback
        originalRowsSnapshot.computeIfAbsent(tableName, k -> new HashMap<>())
                            .putIfAbsent(rowId, new Row(table.getAllRows().stream().filter(r -> r.getId().equals(rowId)).findFirst().orElseThrow(() -> new DatabaseException("Row not found for update: " + rowId))));

        stagedUpdates.computeIfAbsent(tableName, k -> new HashMap<>())
                     .computeIfAbsent(rowId, k -> new HashMap<>())
                     .putAll(updates);
    }

    public void stageDelete(String tableName, UUID rowId) {
        if (!isActive) throw new TransactionException("Transaction is not active.");
        Table table = database.getTable(tableName);
        if (table == null) throw new TableNotFoundException(tableName);

        // Store original row for rollback
        originalRowsSnapshot.computeIfAbsent(tableName, k -> new HashMap<>())
                            .putIfAbsent(rowId, new Row(table.getAllRows().stream().filter(r -> r.getId().equals(rowId)).findFirst().orElseThrow(() -> new DatabaseException("Row not found for delete: " + rowId))));

        stagedDeletes.computeIfAbsent(tableName, k -> new ArrayList<>()).add(rowId);
    }

    public void commit() {
        if (!isActive) throw new TransactionException("Transaction is not active.");
        System.out.println("Committing transaction " + transactionId + "...");
        try {
            // Apply all staged inserts
            for (Map.Entry<String, List<Row>> entry : stagedInserts.entrySet()) {
                Table table = database.getTable(entry.getKey());
                for (Row row : entry.getValue()) {
                    table.insertRow(row);
                }
            }

            // Apply all staged updates
            for (Map.Entry<String, Map<UUID, Map<String, Object>>> entry : stagedUpdates.entrySet()) {
                Table table = database.getTable(entry.getKey());
                for (Map.Entry<UUID, Map<String, Object>> rowEntry : entry.getValue().entrySet()) {
                    table.updateRow(rowEntry.getKey(), rowEntry.getValue());
                }
            }

            // Apply all staged deletes
            for (Map.Entry<String, List<UUID>> entry : stagedDeletes.entrySet()) {
                Table table = database.getTable(entry.getKey());
                for (UUID rowId : entry.getValue()) {
                    table.deleteRow(rowId);
                }
            }
            System.out.println("Transaction " + transactionId + " committed successfully.");
        } catch (Exception e) {
            System.err.println("Error during commit, attempting rollback: " + e.getMessage());
            rollback(); // If commit fails, rollback
            throw new TransactionException("Commit failed, rolled back: " + e.getMessage(), e);
        } finally {
            isActive = false;
        }
    }

    public void rollback() {
        if (!isActive) throw new TransactionException("Transaction is not active.");
        System.out.println("Rolling back transaction " + transactionId + "...");
        // In this simple model, we just discard staged changes.
        // If we had modified actual table data before commit, we'd restore from originalRowsSnapshot.
        // Since we stage, discarding is sufficient.
        stagedInserts.clear();
        stagedUpdates.clear();
        stagedDeletes.clear();
        originalRowsSnapshot.clear(); // Not strictly needed for this simple model, but good practice
        isActive = false;
        System.out.println("Transaction " + transactionId + " rolled back.");
    }
}

// --- 8. Database (The Core) ---
class Database {
    private final Map<String, Table> tables;
    private Transaction activeTransaction;

    public Database() {
        this.tables = new HashMap<>();
    }

    public Table getTable(String tableName) {
        return tables.get(tableName.toLowerCase());
    }

    public QueryResult execute(String sqlCommand) {
        try {
            String commandUpper = sqlCommand.trim().toUpperCase();
            if (commandUpper.startsWith("BEGIN")) {
                beginTransaction();
                return new QueryResult("Transaction started.");
            } else if (commandUpper.startsWith("COMMIT")) {
                commitTransaction();
                return new QueryResult("Transaction committed.");
            } else if (commandUpper.startsWith("ROLLBACK")) {
                rollbackTransaction();
                return new QueryResult("Transaction rolled back.");
            }

            // If a transaction is active, operations are staged
            if (activeTransaction != null && activeTransaction.isActive()) {
                return executeInTransaction(sqlCommand);
            } else {
                // Otherwise, execute directly
                return executeDirectly(sqlCommand);
            }
        } catch (DatabaseException e) {
            return new QueryResult("Error: " + e.getMessage());
        } catch (Exception e) {
            return new QueryResult("Unexpected error: " + e.getMessage());
        }
    }

    private QueryResult executeDirectly(String sqlCommand) {
        // This is a simplified direct execution. In a real DB, even single statements are transactions.
        String commandUpper = sqlCommand.trim().toUpperCase();

        if (commandUpper.startsWith("CREATE TABLE")) {
            return QueryParser.parseCreateTable(sqlCommand, this);
        } else if (commandUpper.startsWith("INSERT INTO")) {
            return QueryParser.parseInsert(sqlCommand, this);
        } else if (commandUpper.startsWith("SELECT")) {
            return QueryParser.parseSelect(sqlCommand, this);
        } else if (commandUpper.startsWith("UPDATE")) {
            return QueryParser.parseUpdate(sqlCommand, this);
        } else if (commandUpper.startsWith("DELETE FROM")) {
            return QueryParser.parseDelete(sqlCommand, this);
        } else if (commandUpper.startsWith("CREATE INDEX")) {
            return QueryParser.parseCreateIndex(sqlCommand, this);
        } else if (commandUpper.startsWith("DROP TABLE")) {
            return QueryParser.parseDropTable(sqlCommand, this);
        } else {
            return new QueryResult("Unknown command: " + sqlCommand);
        }
    }

    private QueryResult executeInTransaction(String sqlCommand) {
        String commandUpper = sqlCommand.trim().toUpperCase();
        if (commandUpper.startsWith("CREATE TABLE") || commandUpper.startsWith("DROP TABLE") || commandUpper.startsWith("CREATE INDEX") || commandUpper.startsWith("DROP INDEX")) {
            throw new TransactionException("DDL (CREATE/DROP TABLE/INDEX) commands are not allowed within a transaction in this simple DB.");
        }

        if (commandUpper.startsWith("INSERT INTO")) {
            return QueryParser.parseInsert(sqlCommand, this, activeTransaction);
        } else if (commandUpper.startsWith("UPDATE")) {
            return QueryParser.parseUpdate(sqlCommand, this, activeTransaction);
        } else if (commandUpper.startsWith("DELETE FROM")) {
            return QueryParser.parseDelete(sqlCommand, this, activeTransaction);
        } else if (commandUpper.startsWith("SELECT")) {
            // SELECTs can run against the current (pre-transaction) state for simplicity
            // or against the staged state for full isolation. For simplicity, current state.
            return QueryParser.parseSelect(sqlCommand, this);
        } else {
            return new QueryResult("Unknown command within transaction: " + sqlCommand);
        }
    }

    // --- Transaction Management ---
    public void beginTransaction() {
        if (activeTransaction != null && activeTransaction.isActive()) {
            throw new TransactionException("Another transaction is already active. Please commit or rollback first.");
        }
        activeTransaction = new Transaction(this);
        System.out.println("Transaction " + activeTransaction.getId() + " started.");
    }

    public void commitTransaction() {
        if (activeTransaction == null || !activeTransaction.isActive()) {
            throw new TransactionException("No active transaction to commit.");
        }
        activeTransaction.commit();
        activeTransaction = null;
    }

    public void rollbackTransaction() {
        if (activeTransaction == null || !activeTransaction.isActive()) {
            throw new TransactionException("No active transaction to rollback.");
        }
        activeTransaction.rollback();
        activeTransaction = null;
    }

    // --- DDL Operations (exposed for QueryParser) ---
    public void createTable(String tableName, List<Column> columns) {
        String lowerCaseTableName = tableName.toLowerCase();
        if (tables.containsKey(lowerCaseTableName)) {
            throw new DatabaseException("Table '" + tableName + "' already exists.");
        }
        TableSchema schema = new TableSchema(columns);
        tables.put(lowerCaseTableName, new Table(tableName, schema));
        System.out.println("Table '" + tableName + "' created successfully.");
    }

    public void dropTable(String tableName) {
        String lowerCaseTableName = tableName.toLowerCase();
        if (!tables.containsKey(lowerCaseTableName)) {
            throw new TableNotFoundException(tableName);
        }
        tables.remove(lowerCaseTableName);
        System.out.println("Table '" + tableName + "' dropped successfully.");
    }
}

// --- 9. QueryParser (Simplified) ---
class QueryParser {

    private static final Pattern CREATE_TABLE_PATTERN = Pattern.compile(
            "CREATE TABLE\\s+(\\w+)\\s*\$(.+)\$", Pattern.CASE_INSENSITIVE);
    private static final Pattern COLUMN_DEF_PATTERN = Pattern.compile(
            "(\\w+)\\s+(STRING|INTEGER|DOUBLE|BOOLEAN)(\\s+PRIMARY KEY)?", Pattern.CASE_INSENSITIVE);
    private static final Pattern INSERT_PATTERN = Pattern.compile(
            "INSERT INTO\\s+(\\w+)\\s+VALUES\\s*\$(.+)\$", Pattern.CASE_INSENSITIVE);
    private static final Pattern SELECT_PATTERN = Pattern.compile(
            "SELECT\\s+(.+?)\\s+FROM\\s+(\\w+)(?:\\s+WHERE\\s+(.+))?", Pattern.CASE_INSENSITIVE);
    private static final Pattern UPDATE_PATTERN = Pattern.compile(
            "UPDATE\\s+(\\w+)\\s+SET\\s+(.+?)(?:\\s+WHERE\\s+(.+))?", Pattern.CASE_INSENSITIVE);
    private static final Pattern DELETE_PATTERN = Pattern.compile(
            "DELETE FROM\\s+(\\w+)(?:\\s+WHERE\\s+(.+))?", Pattern.CASE_INSENSITIVE);
    private static final Pattern CREATE_INDEX_PATTERN = Pattern.compile(
            "CREATE INDEX\\s+(\\w+)\\s+ON\\s+(\\w+)\\s*\$(.+)\$", Pattern.CASE_INSENSITIVE); // Index_name ON Table_name (Column_name)
    private static final Pattern DROP_TABLE_PATTERN = Pattern.compile(
            "DROP TABLE\\s+(\\w+)", Pattern.CASE_INSENSITIVE);


    public static QueryResult parseCreateTable(String sql, Database db) {
        Matcher matcher = CREATE_TABLE_PATTERN.matcher(sql);
        if (!matcher.matches()) {
            return new QueryResult("Invalid CREATE TABLE syntax.");
        }
        String tableName = matcher.group(1);
        String columnsDef = matcher.group(2);

        List<Column> columns = new ArrayList<>();
        for (String colDef : columnsDef.split(",")) {
            Matcher colMatcher = COLUMN_DEF_PATTERN.matcher(colDef.trim());
            if (!colMatcher.matches()) {
                return new QueryResult("Invalid column definition: " + colDef);
            }
            String colName = colMatcher.group(1);
            DataType colType = DataType.valueOf(colMatcher.group(2).toUpperCase());
            boolean isPk = colMatcher.group(3) != null;
            columns.add(new Column(colName, colType, isPk));
        }
        db.createTable(tableName, columns);
        return new QueryResult("Table '" + tableName + "' created.");
    }

    public static QueryResult parseInsert(String sql, Database db) {
        return parseInsert(sql, db, null);
    }

    public static QueryResult parseInsert(String sql, Database db, Transaction tx) {
        Matcher matcher = INSERT_PATTERN.matcher(sql);
        if (!matcher.matches()) {
            return new QueryResult("Invalid INSERT INTO syntax.");
        }
        String tableName = matcher.group(1);
        String valuesStr = matcher.group(2);

        Table table = db.getTable(tableName);
        if (table == null) throw new TableNotFoundException(tableName);

        List<Object> values = new ArrayList<>();
        String[] rawValues = valuesStr.split(",(?=(?:[^\"]*\"[^\"]*\")*[^\"]*$)"); // Split by comma, ignore commas in quotes
        List<Column> columns = table.getSchema().getColumns();

        if (rawValues.length != columns.size()) {
            return new QueryResult("Number of values (" + rawValues.length + ") does not match number of columns (" + columns.size() + ").");
        }

        for (int i = 0; i < rawValues.length; i++) {
            String val = rawValues[i].trim();
            // Remove quotes for string values
            if (val.startsWith("'") && val.endsWith("'")) {
                val = val.substring(1, val.length() - 1);
            }
            values.add(columns.get(i).getType().parse(val));
        }

        if (tx != null) {
            tx.stageInsert(tableName, values);
            return new QueryResult("Insert staged for table '" + tableName + "'.");
        } else {
            table.insertRow(new Row(createRowMap(table.getSchema(), values)));
            return new QueryResult("1 row inserted into '" + tableName + "'.");
        }
    }

    public static QueryResult parseSelect(String sql, Database db) {
        Matcher matcher = SELECT_PATTERN.matcher(sql);
        if (!matcher.matches()) {
            return new QueryResult("Invalid SELECT syntax.");
        }
        String selectColsStr = matcher.group(1);
        String tableName = matcher.group(2);
        String whereClause = matcher.group(3);

        Table table = db.getTable(tableName);
        if (table == null) throw new TableNotFoundException(tableName);

        List<String> selectColumns;
        if (selectColsStr.trim().equals("*")) {
            selectColumns = table.getSchema().getColumns().stream().map(Column::getName).collect(Collectors.toList());
        } else {
            selectColumns = Arrays.stream(selectColsStr.split(","))
                                  .map(String::trim)
                                  .collect(Collectors.toList());
            for (String col : selectColumns) {
                if (table.getSchema().getColumn(col) == null) {
                    throw new ColumnNotFoundException(col, tableName);
                }
            }
        }

        Predicate<Row> filter = parseWhereClause(whereClause, table.getSchema());

        List<Map<String, Object>> results = table.selectRows(filter, selectColumns);
        return new QueryResult(selectColumns, results);
    }

    public static QueryResult parseUpdate(String sql, Database db) {
        return parseUpdate(sql, db, null);
    }

    public static QueryResult parseUpdate(String sql, Database db, Transaction tx) {
        Matcher matcher = UPDATE_PATTERN.matcher(sql);
        if (!matcher.matches()) {
            return new QueryResult("Invalid UPDATE syntax.");
        }
        String tableName = matcher.group(1);
        String setClause = matcher.group(2);
        String whereClause = matcher.group(3);

        Table table = db.getTable(tableName);
        if (table == null) throw new TableNotFoundException(tableName);

        Map<String, Object> updates = new HashMap<>();
        for (String setPart : setClause.split(",")) {
            String[] parts = setPart.trim().split("=", 2);
            if (parts.length != 2) return new QueryResult("Invalid SET clause: " + setPart);
            String colName = parts[0].trim();
            String valStr = parts[1].trim();

            Column column = table.getSchema().getColumn(colName);
            if (column == null) throw new ColumnNotFoundException(colName, tableName);

            if (valStr.startsWith("'") && valStr.endsWith("'")) {
                valStr = valStr.substring(1, valStr.length() - 1);
            }
            updates.put(colName, column.getType().parse(valStr));
        }

        Predicate<Row> filter = parseWhereClause(whereClause, table.getSchema());
        int updatedCount = 0;

        for (Row row : table.getAllRows()) {
            if (filter.test(row)) {
                if (tx != null) {
                    tx.stageUpdate(tableName, row.getId(), updates);
                } else {
                    table.updateRow(row.getId(), updates);
                }
                updatedCount++;
            }
        }
        return new QueryResult(updatedCount + " rows " + (tx != null ? "staged for update" : "updated") + " in '" + tableName + "'.");
    }

    public static QueryResult parseDelete(String sql, Database db) {
        return parseDelete(sql, db, null);
    }

    public static QueryResult parseDelete(String sql, Database db, Transaction tx) {
        Matcher matcher = DELETE_PATTERN.matcher(sql);
        if (!matcher.matches()) {
            return new QueryResult("Invalid DELETE FROM syntax.");
        }
        String tableName = matcher.group(1);
        String whereClause = matcher.group(2);

        Table table = db.getTable(tableName);
        if (table == null) throw new TableNotFoundException(tableName);

        Predicate<Row> filter = parseWhereClause(whereClause, table.getSchema());
        List<UUID> rowsToDelete = table.getAllRows().stream()
                                     .filter(filter)
                                     .map(Row::getId)
                                     .collect(Collectors.toList());
        int deletedCount = 0;
        for (UUID rowId : rowsToDelete) {
            if (tx != null) {
                tx.stageDelete(tableName, rowId);
            } else {
                table.deleteRow(rowId);
            }
            deletedCount++;
        }
        return new QueryResult(deletedCount + " rows " + (tx != null ? "staged for delete" : "deleted") + " from '" + tableName + "'.");
    }

    public static QueryResult parseCreateIndex(String sql, Database db) {
        Matcher matcher = CREATE_INDEX_PATTERN.matcher(sql);
        if (!matcher.matches()) {
            return new QueryResult("Invalid CREATE INDEX syntax. Expected: CREATE INDEX <index_name> ON <table_name> (<column_name>)");
        }
        String indexName = matcher.group(1); // Not used for now, as index is just column name
        String tableName = matcher.group(2);
        String columnName = matcher.group(3);

        Table table = db.getTable(tableName);
        if (table == null) throw new TableNotFoundException(tableName);

        table.createIndex(columnName);
        return new QueryResult("Index created on table '" + tableName + "', column '" + columnName + "'.");
    }

    public static QueryResult parseDropTable(String sql, Database db) {
        Matcher matcher = DROP_TABLE_PATTERN.matcher(sql);
        if (!matcher.matches()) {
            return new QueryResult("Invalid DROP TABLE syntax. Expected: DROP TABLE <table_name>");
        }
        String tableName = matcher.group(1);
        db.dropTable(tableName);
        return new QueryResult("Table '" + tableName + "' dropped.");
    }

    // Helper to create a Row's value map from schema and ordered values
    private static Map<String, Object> createRowMap(TableSchema schema, List<Object> values) {
        Map<String, Object> rowMap = new HashMap<>();
        List<Column> columns = schema.getColumns();
        for (int i = 0; i < columns.size(); i++) {
            rowMap.put(columns.get(i).getName(), values.get(i));
        }
        return rowMap;
    }

    // Parses WHERE clause into a Predicate<Row>
    private static Predicate<Row> parseWhereClause(String whereClause, TableSchema schema) {
        if (whereClause == null || whereClause.trim().isEmpty()) {
            return row -> true; // No filter
        }

        // Very basic WHERE clause parsing: only single 'column = value' supported
        // No AND/OR, no other operators
        String[] parts = whereClause.trim().split("=", 2);
        if (parts.length != 2) {
            throw new DatabaseException("Unsupported WHERE clause format. Only 'column = value' is supported.");
        }
        String colName = parts[0].trim();
        String valStr = parts[1].trim();

        Column column = schema.getColumn(colName);
        if (column == null) {
            throw new ColumnNotFoundException(colName, schema.getColumns().stream().map(Column::getName).collect(Collectors.joining(", ")));
        }

        // Remove quotes for string values
        if (valStr.startsWith("'") && valStr.endsWith("'")) {
            valStr = valStr.substring(1, valStr.length() - 1);
        }
        Object targetValue = column.getType().parse(valStr);

        return row -> {
            Object rowValue = row.getValue(colName);
            if (rowValue == null) {
                return targetValue == null;
            }
            return rowValue.equals(targetValue);
        };
    }
}

// --- 10. QueryResult ---
class QueryResult {
    private final List<String> columns;
    private final List<Map<String, Object>> rows;
    private final String message;

    // For SELECT queries
    public QueryResult(List<String> columns, List<Map<String, Object>> rows) {
        this.columns = columns;
        this.rows = rows;
        this.message = null;
    }

    // For DDL/DML operations or error messages
    public QueryResult(String message) {
        this.columns = Collections.emptyList();
        this.rows = Collections.emptyList();
        this.message = message;
    }

    public List<String> getColumns() { return columns; }
    public List<Map<String, Object>> getRows() { return rows; }
    public String getMessage() { return message; }

    public boolean isSuccess() { return message == null || !message.startsWith("Error:"); }
    public boolean hasData() { return rows != null && !rows.isEmpty(); }

    public void print() {
        if (message != null) {
            System.out.println(message);
        } else if (hasData()) {
            // Print header
            System.out.println(String.join("\t|\t", columns));
            System.out.println("------------------------------------");
            // Print data
            for (Map<String, Object> row : rows) {
                List<String> rowValues = columns.stream()
                                                .map(col -> String.valueOf(row.getOrDefault(col, "NULL")))
                                                .collect(Collectors.toList());
                System.out.println(String.join("\t|\t", rowValues));
            }
        } else {
            System.out.println("Query executed successfully, no data returned.");
        }
    }
}

// --- 11. Main Application ---
public class InMemoryDatabaseApp {
    public static void main(String[] args) {
        Database database = new Database();
        Scanner scanner = new Scanner(System.in);

        System.out.println("Welcome to the Siemens In-Memory Database!");
        System.out.println("Type 'help' for commands, 'exit' to quit.");

        while (true) {
            System.out.print("DB> ");
            String command = scanner.nextLine().trim();

            if (command.equalsIgnoreCase("exit")) {
                System.out.println("Exiting database. Goodbye!");
                break;
            } else if (command.equalsIgnoreCase("help")) {
                printHelp();
                continue;
            }

            QueryResult result = database.execute(command);
            result.print();
        }
        scanner.close();
    }

    private static void printHelp() {
        System.out.println("\n--- Supported SQL-like Commands ---");
        System.out.println("CREATE TABLE <table_name> (<col1_name> <TYPE> [PRIMARY KEY], <col2_name> <TYPE>, ...)");
        System.out.println("  Example: CREATE TABLE users (id INTEGER PRIMARY KEY, name STRING, email STRING)");
        System.out.println("INSERT INTO <table_name> VALUES (<val1>, <val2>, ...)");
        System.out.println("  Example: INSERT INTO users VALUES (1, 'Alice', 'alice@example.com')");
        System.out.println("  Example: INSERT INTO users VALUES (2, 'Bob', 'bob@example.com')");
        System.out.println("SELECT <col1>, <col2>, ... FROM <table_name> [WHERE <column> = <value>]");
        System.out.println("  Example: SELECT * FROM users");
        System.out.println("  Example: SELECT name, email FROM users WHERE id = 1");
        System.out.println("UPDATE <table_name> SET <col1> = <val1>, <col2> = <val2> [WHERE <column> = <value>]");
        System.out.println("  Example: UPDATE users SET name = 'Alicia' WHERE id = 1");
        System.out.println("DELETE FROM <table_name> [WHERE <column> = <value>]");
        System.out.println("  Example: DELETE FROM users WHERE id = 2");
        System.out.println("CREATE INDEX <index_name> ON <table_name> (<column_name>)");
        System.out.println("  Example: CREATE INDEX idx_email ON users (email)");
        System.out.println("DROP TABLE <table_name>");
        System.out.println("  Example: DROP TABLE users");
        System.out.println("BEGIN                               - Start a new transaction");
        System.out.println("COMMIT                              - Commit the active transaction");
        System.out.println("ROLLBACK                            - Rollback the active transaction");
        System.out.println("-----------------------------------\n");
    }
}