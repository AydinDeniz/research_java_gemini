import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

// --- Custom Exceptions for specific error conditions ---

/**
 * Thrown when a user attempts an operation without sufficient permissions.
 */
class PermissionDeniedException extends RuntimeException {
    public PermissionDeniedException(String message) {
        super(message);
    }
}

/**
 * Thrown when a requested file or directory does not exist.
 */
class FileNotFoundException extends RuntimeException {
    public FileNotFoundException(String message) {
        super(message);
    }
}

/**
 * Thrown when a provided path is malformed or refers to an invalid location.
 */
class InvalidPathException extends RuntimeException {
    public InvalidPathException(String message) {
        super(message);
    }
}

/**
 * Thrown when an attempt is made to create a file or directory that already exists.
 */
class AlreadyExistsException extends RuntimeException {
    public AlreadyExistsException(String message) {
        super(message);
    }
}

// --- User Class ---

/**
 * Represents a user in the virtual file system.
 */
class User {
    private String username;
    private String password; // For simplicity, passwords are not hashed in this simulation

    public User(String username, String password) {
        this.username = username;
        this.password = password;
    }

    public String getUsername() {
        return username;
    }

    public boolean checkPassword(String password) {
        return this.password.equals(password);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        User user = (User) o;
        return username.equals(user.username);
    }

    @Override
    public int hashCode() {
        return Objects.hash(username);
    }

    @Override
    public String toString() {
        return username;
    }
}

// --- FileSystemNode (Abstract Base Class for Files and Directories) ---

/**
 * Abstract base class for all nodes (files and directories) in the file system tree.
 * Handles common properties like name, parent, ownership, timestamps, and permissions.
 */
abstract class FileSystemNode {
    protected String name;
    protected VirtualDirectory parent;
    protected User owner;
    protected LocalDateTime creationTime;
    protected LocalDateTime lastModifiedTime;

    // Simplified permissions: owner can read/write, others can read/write
    protected boolean ownerCanRead;
    protected boolean ownerCanWrite;
    protected boolean othersCanRead;
    protected boolean othersCanWrite;

    public FileSystemNode(String name, VirtualDirectory parent, User owner) {
        if (name == null || name.trim().isEmpty() || name.contains("/")) {
            throw new IllegalArgumentException("Invalid node name: '" + name + "'. Name cannot be empty or contain '/'.");
        }
        this.name = name;
        this.parent = parent;
        this.owner = owner;
        this.creationTime = LocalDateTime.now();
        this.lastModifiedTime = LocalDateTime.now();
        // Default permissions: owner can read/write, others can only read
        this.ownerCanRead = true;
        this.ownerCanWrite = true;
        this.othersCanRead = true;
        this.othersCanWrite = false;
    }

    public String getName() {
        return name;
    }

    // This setter is used internally for 'mv' command to rename a node
    public void setName(String name) {
        if (name == null || name.trim().isEmpty() || name.contains("/")) {
            throw new IllegalArgumentException("Invalid node name: '" + name + "'. Name cannot be empty or contain '/'.");
        }
        this.name = name;
        updateLastModifiedTime();
    }

    public VirtualDirectory getParent() {
        return parent;
    }

    // Used when moving a node to a new parent directory
    public void setParent(VirtualDirectory parent) {
        this.parent = parent;
        this.lastModifiedTime = LocalDateTime.now();
    }

    public User getOwner() {
        return owner;
    }

    public LocalDateTime getCreationTime() {
        return creationTime;
    }

    public LocalDateTime getLastModifiedTime() {
        return lastModifiedTime;
    }

    /**
     * Updates the last modified timestamp of this node and propagates the change up to its parent.
     */
    public void updateLastModifiedTime() {
        this.lastModifiedTime = LocalDateTime.now();
        if (parent != null && !parent.equals(this)) { // Avoid infinite loop for root
            parent.updateLastModifiedTime();
        }
    }

    public abstract boolean isDirectory();

    // --- Permission Checks ---

    /**
     * Checks if the given user has read access to this node.
     */
    public boolean canRead(User user) {
        if (user.equals(owner)) {
            return ownerCanRead;
        } else {
            return othersCanRead;
        }
    }

    /**
     * Checks if the given user has write access to this node.
     */
    public boolean canWrite(User user) {
        if (user.equals(owner)) {
            return ownerCanWrite;
        } else {
            return othersCanWrite;
        }
    }

    /**
     * Changes the permissions for this node. Only the owner can perform this action.
     *
     * @param requestingUser The user attempting to change permissions.
     * @param ownerRead      True if owner should have read access.
     * @param ownerWrite     True if owner should have write access.
     * @param othersRead     True if others should have read access.
     * @param othersWrite    True if others should have write access.
     * @throws PermissionDeniedException if the requesting user is not the owner.
     */
    public void setPermissions(User requestingUser, boolean ownerRead, boolean ownerWrite, boolean othersRead, boolean othersWrite) {
        if (!requestingUser.equals(owner)) {
            throw new PermissionDeniedException("Permission denied: Only the owner can change permissions for '" + getName() + "'.");
        }
        this.ownerCanRead = ownerRead;
        this.ownerCanWrite = ownerWrite;
        this.othersCanRead = othersRead;
        this.othersCanWrite = othersWrite;
        updateLastModifiedTime();
    }

    /**
     * Returns a Unix-like string representation of the node's permissions.
     * (e.g., "drwxr--", "-rw-r--")
     */
    public String getPermissionString() {
        StringBuilder sb = new StringBuilder();
        sb.append(isDirectory() ? "d" : "-");
        sb.append(ownerCanRead ? "r" : "-");
        sb.append(ownerCanWrite ? "w" : "-");
        sb.append(othersCanRead ? "r" : "-");
        sb.append(othersCanWrite ? "w" : "-");
        return sb.toString();
    }
}

// --- VirtualFile Class ---

/**
 * Represents a file in the virtual file system.
 */
class VirtualFile extends FileSystemNode {
    private StringBuilder content; // Using StringBuilder for mutable text content

    public VirtualFile(String name, VirtualDirectory parent, User owner) {
        super(name, parent, owner);
        this.content = new StringBuilder();
    }

    @Override
    public boolean isDirectory() {
        return false;
    }

    /**
     * Reads and returns the content of the file.
     *
     * @param user The user attempting to read the file.
     * @return The file's content as a String.
     * @throws PermissionDeniedException if the user does not have read access.
     */
    public String read(User user) {
        if (!canRead(user)) {
            throw new PermissionDeniedException("Permission denied: Cannot read file '" + getName() + "'");
        }
        updateLastModifiedTime(); // Reading also counts as a form of access
        return content.toString();
    }

    /**
     * Overwrites the file's content with the given data.
     *
     * @param user The user attempting to write to the file.
     * @param data The new content for the file.
     * @throws PermissionDeniedException if the user does not have write access.
     */
    public void write(User user, String data) {
        if (!canWrite(user)) {
            throw new PermissionDeniedException("Permission denied: Cannot write to file '" + getName() + "'");
        }
        this.content.setLength(0); // Clear existing content
        this.content.append(data);
        updateLastModifiedTime();
    }

    /**
     * Appends the given data to the end of the file's current content.
     *
     * @param user The user attempting to append to the file.
     * @param data The content to append.
     * @throws PermissionDeniedException if the user does not have write access.
     */
    public void append(User user, String data) {
        if (!canWrite(user)) {
            throw new PermissionDeniedException("Permission denied: Cannot append to file '" + getName() + "'");
        }
        this.content.append(data);
        updateLastModifiedTime();
    }

    /**
     * Returns the size of the file content in characters.
     */
    public long getSize() {
        return content.length();
    }
}

// --- VirtualDirectory Class ---

/**
 * Represents a directory in the virtual file system.
 */
class VirtualDirectory extends FileSystemNode {
    private Map<String, FileSystemNode> children;

    public VirtualDirectory(String name, VirtualDirectory parent, User owner) {
        super(name, parent, owner);
        this.children = new HashMap<>();
    }

    @Override
    public boolean isDirectory() {
        return true;
    }

    /**
     * Adds a child node (file or directory) to this directory.
     *
     * @param user The user attempting to add the node.
     * @param node The FileSystemNode to add.
     * @throws PermissionDeniedException if the user does not have write access to this directory.
     * @throws AlreadyExistsException    if a node with the same name already exists.
     */
    public void addNode(User user, FileSystemNode node) {
        if (!canWrite(user)) {
            throw new PermissionDeniedException("Permission denied: Cannot add to directory '" + getName() + "'");
        }
        if (children.containsKey(node.getName())) {
            throw new AlreadyExistsException("'" + node.getName() + "' already exists in '" + getFullPath() + "'");
        }
        children.put(node.getName(), node);
        node.setParent(this); // Set the parent of the added node
        updateLastModifiedTime();
    }

    /**
     * Removes a child node from this directory.
     *
     * @param user     The user attempting to remove the node.
     * @param nodeName The name of the node to remove.
     * @throws PermissionDeniedException if the user does not have write access to this directory.
     * @throws FileNotFoundException     if the node to remove does not exist.
     */
    public void removeNode(User user, String nodeName) {
        if (!canWrite(user)) {
            throw new PermissionDeniedException("Permission denied: Cannot remove from directory '" + getName() + "'");
        }
        if (!children.containsKey(nodeName)) {
            throw new FileNotFoundException("'" + nodeName + "' not found in '" + getFullPath() + "'");
        }
        children.remove(nodeName);
        updateLastModifiedTime();
    }

    /**
     * Finds a child node by its name within this directory.
     *
     * @param name The name of the child node.
     * @return The FileSystemNode if found, otherwise null.
     */
    public FileSystemNode findNode(String name) {
        return children.get(name);
    }

    /**
     * Returns a list of all child nodes in this directory.
     *
     * @param user The user attempting to list contents.
     * @return A list of FileSystemNode children.
     * @throws PermissionDeniedException if the user does not have read access to this directory.
     */
    public List<FileSystemNode> listContents(User user) {
        if (!canRead(user)) {
            throw new PermissionDeniedException("Permission denied: Cannot list contents of directory '" + getName() + "'");
        }
        return new ArrayList<>(children.values());
    }

    /**
     * Checks if the directory contains any child nodes.
     */
    public boolean isEmpty() {
        return children.isEmpty();
    }

    /**
     * Recursively constructs the full path of this directory from the root.
     */
    public String getFullPath() {
        if (parent == null || name.equals("/")) { // Root directory
            return "/";
        }
        if (parent.getName().equals("/")) { // Direct child of root
            return "/" + name;
        }
        return parent.getFullPath() + "/" + name;
    }
}

// --- VirtualFileSystem (Main Logic and Command Handler) ---

/**
 * The central class managing the virtual file system.
 * It handles user sessions, path resolution, and command execution.
 */
class VirtualFileSystem {
    private VirtualDirectory root;
    protected VirtualDirectory currentDirectory; // Accessible for prompt generation
    protected User currentUser; // Accessible for prompt generation
    private Map<String, User> users;

    public VirtualFileSystem() {
        this.users = new HashMap<>();
        // Create a default admin user and log them in
        User admin = new User("admin", "adminpass");
        users.put(admin.getUsername(), admin);
        this.currentUser = admin;

        this.root = new VirtualDirectory("/", null, admin);
        this.currentDirectory = root;
        // The root's parent is conceptually itself for '..' to work at root level
        root.setParent(root);
        System.out.println("Virtual File System initialized. Logged in as: " + currentUser.getUsername());
    }

    // --- User Management ---

    /**
     * Creates a new user in the system.
     *
     * @param username The username for the new user.
     * @param password The password for the new user.
     */
    public void createUser(String username, String password) {
        if (users.containsKey(username)) {
            System.out.println("Error: User '" + username + "' already exists.");
            return;
        }
        User newUser = new User(username, password);
        users.put(username, newUser);
        System.out.println("User '" + username + "' created successfully.");
    }

    /**
     * Logs in a user, changing the current session's user.
     *
     * @param username The username to log in with.
     * @param password The password for the user.
     */
    public void loginUser(String username, String password) {
        User user = users.get(username);
        if (user == null || !user.checkPassword(password)) {
            System.out.println("Error: Invalid username or password.");
            return;
        }
        this.currentUser = user;
        System.out.println("Logged in as: " + currentUser.getUsername());
    }

    // --- Path Resolution Helper ---

    /**
     * Resolves a given path (absolute or relative) to a FileSystemNode.
     *
     * @param path The path string (e.g., "/dir/file.txt", "subdir/").
     * @param resolveParent If true, and the path refers to a non-existent child,
     *                      it returns the parent directory. Useful for create/move operations.
     * @return The resolved FileSystemNode.
     * @throws FileNotFoundException if the path does not exist.
     * @throws InvalidPathException  if the path is malformed or navigates into a file.
     */
    private FileSystemNode resolvePath(String path, boolean resolveParent) {
        VirtualDirectory startDir = currentDirectory;
        String[] pathParts = path.split("/");
        FileSystemNode currentNode = null;

        if (path.startsWith("/")) { // Absolute path
            startDir = root;
            if (pathParts.length == 0 || (pathParts.length == 1 && pathParts[0].isEmpty())) { // Path is just "/"
                return root;
            }
            pathParts = Arrays.copyOfRange(pathParts, 1, pathParts.length); // Remove leading empty string from split
        }

        currentNode = startDir;
        for (int i = 0; i < pathParts.length; i++) {
            String part = pathParts[i];
            if (part.isEmpty() || part.equals(".")) {
                continue; // Skip empty parts or current directory reference
            } else if (part.equals("..")) {
                if (currentNode instanceof VirtualDirectory) {
                    // Cannot go above root's parent (which is root itself)
                    currentNode = ((VirtualDirectory) currentNode).getParent();
                } else {
                    throw new InvalidPathException("Cannot navigate '..' from a file node.");
                }
            } else {
                if (currentNode instanceof VirtualDirectory) {
                    VirtualDirectory dir = (VirtualDirectory) currentNode;
                    FileSystemNode nextNode = dir.findNode(part);
                    if (nextNode == null) {
                        // If we need to resolve the parent and this is the last part, return the current directory
                        if (resolveParent && i == pathParts.length - 1) {
                            return dir;
                        }
                        throw new FileNotFoundException("Path not found: '" + path + "' (segment '" + part + "' not found).");
                    }
                    currentNode = nextNode;
                } else {
                    throw new InvalidPathException("Cannot navigate into a file: '" + part + "' is not a directory.");
                }
            }
        }
        return currentNode;
    }

    /**
     * Helper to extract the parent directory and the name of the target node from a path string.
     *
     * @param path The full path to the target node.
     * @return A Pair containing the parent VirtualDirectory and the target node's name.
     * @throws InvalidPathException if the parent path is not a directory.
     * @throws FileNotFoundException if the parent path does not exist.
     */
    private Pair<VirtualDirectory, String> getParentAndName(String path) {
        String[] pathParts = path.split("/");
        String name = pathParts[pathParts.length - 1];

        // Handle cases like "file.txt" (in current dir) or "/file.txt"
        if (pathParts.length == 1 && !path.startsWith("/")) { // e.g., "file.txt"
            return new Pair<>(currentDirectory, name);
        }
        if (path.equals("/")) { // Special case for root itself
             throw new InvalidPathException("Cannot create/move directly at root with this command structure.");
        }

        // Construct parent path string
        String parentPath = path.substring(0, path.length() - name.length());
        if (parentPath.isEmpty()) { // e.g., "file.txt" in current directory
            return new Pair<>(currentDirectory, name);
        }
        if (parentPath.equals("/")) { // e.g., "/file.txt"
            return new Pair<>(root, name);
        }
        // Remove trailing slash if present for path resolution
        if (parentPath.endsWith("/")) {
            parentPath = parentPath.substring(0, parentPath.length() - 1);
        }

        FileSystemNode parentNode = resolvePath(parentPath, false);
        if (!(parentNode instanceof VirtualDirectory)) {
            throw new InvalidPathException("Parent path is not a directory: '" + parentPath + "'");
        }
        return new Pair<>((VirtualDirectory) parentNode, name);
    }

    // --- File System Commands ---

    /**
     * Prints the full path of the current working directory.
     */
    public void pwd() {
        System.out.println(currentDirectory.getFullPath());
    }

    /**
     * Lists the contents of a specified directory or the current directory.
     *
     * @param path The path to the directory to list. If empty, lists current directory.
     */
    public void ls(String path) {
        VirtualDirectory targetDir;
        try {
            if (path == null || path.isEmpty() || path.equals(".")) {
                targetDir = currentDirectory;
            } else {
                FileSystemNode node = resolvePath(path, false);
                if (!(node instanceof VirtualDirectory)) {
                    System.out.println("Error: '" + path + "' is not a directory.");
                    return;
                }
                targetDir = (VirtualDirectory) node;
            }

            List<FileSystemNode> contents = targetDir.listContents(currentUser);
            if (contents.isEmpty()) {
                System.out.println("  (empty)");
                return;
            }
            // Sort by type (directories first), then by name
            contents.sort(Comparator
                    .comparing(FileSystemNode::isDirectory, Comparator.reverseOrder())
                    .thenComparing(FileSystemNode::getName));

            for (FileSystemNode node : contents) {
                String type = node.isDirectory() ? "D" : "F";
                String permissions = node.getPermissionString();
                String ownerName = node.getOwner().getUsername();
                String size = node.isDirectory() ? "" : String.format("%5d", ((VirtualFile) node).getSize());
                String lastModified = node.getLastModifiedTime().format(java.time.format.DateTimeFormatter.ofPattern("MMM dd HH:mm"));
                System.out.printf("%s %s %-8s %s %-12s %s%n",
                        type, permissions, ownerName, size, lastModified, node.getName());
            }
        } catch (PermissionDeniedException | FileNotFoundException | InvalidPathException e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    /**
     * Changes the current working directory.
     *
     * @param path The path to the new directory.
     */
    public void cd(String path) {
        if (path == null || path.isEmpty() || path.equals(".")) {
            // Stay in current directory
            return;
        }
        try {
            FileSystemNode targetNode = resolvePath(path, false);
            if (!(targetNode instanceof VirtualDirectory)) {
                System.out.println("Error: '" + path + "' is not a directory.");
                return;
            }
            if (!targetNode.canRead(currentUser)) { // Need read permission to enter a directory
                throw new PermissionDeniedException("Permission denied: Cannot access directory '" + path + "'");
            }
            currentDirectory = (VirtualDirectory) targetNode;
        } catch (FileNotFoundException | InvalidPathException | PermissionDeniedException e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    /**
     * Creates a new directory at the specified path.
     *
     * @param path The path for the new directory.
     */
    public void mkdir(String path) {
        try {
            Pair<VirtualDirectory, String> parentAndName = getParentAndName(path);
            VirtualDirectory parentDir = parentAndName.getKey();
            String dirName = parentAndName.getValue();

            VirtualDirectory newDir = new VirtualDirectory(dirName, parentDir, currentUser);
            parentDir.addNode(currentUser, newDir); // addNode performs permission and existence checks
            System.out.println("Directory '" + path + "' created.");
        } catch (PermissionDeniedException | FileNotFoundException | InvalidPathException | AlreadyExistsException e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    /**
     * Creates an empty file or updates the last modified timestamp of an existing file.
     *
     * @param path The path for the file.
     */
    public void touch(String path) {
        try {
            Pair<VirtualDirectory, String> parentAndName = getParentAndName(path);
            VirtualDirectory parentDir = parentAndName.getKey();
            String fileName = parentAndName.getValue();

            FileSystemNode existingNode = parentDir.findNode(fileName);
            if (existingNode != null) {
                if (existingNode instanceof VirtualFile) {
                    existingNode.updateLastModifiedTime();
                    System.out.println("File '" + path + "' touched (modified time updated).");
                    return;
                } else {
                    throw new AlreadyExistsException("A directory with name '" + fileName + "' already exists at '" + parentDir.getFullPath() + "'.");
                }
            }

            VirtualFile newFile = new VirtualFile(fileName, parentDir, currentUser);
            parentDir.addNode(currentUser, newFile); // addNode performs permission and existence checks
            System.out.println("File '" + path + "' created.");
        } catch (PermissionDeniedException | FileNotFoundException | InvalidPathException | AlreadyExistsException e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    /**
     * Displays the content of a specified file.
     *
     * @param path The path to the file.
     */
    public void cat(String path) {
        try {
            FileSystemNode node = resolvePath(path, false);
            if (!(node instanceof VirtualFile)) {
                System.out.println("Error: '" + path + "' is not a file.");
                return;
            }
            VirtualFile file = (VirtualFile) node;
            System.out.println(file.read(currentUser));
        } catch (FileNotFoundException | InvalidPathException | PermissionDeniedException e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    /**
     * Writes or appends content to a file.
     *
     * @param content The string content to write.
     * @param path    The path to the target file.
     * @param append  If true, appends content; otherwise, overwrites.
     */
    public void echo(String content, String path, boolean append) {
        try {
            Pair<VirtualDirectory, String> parentAndName = getParentAndName(path);
            VirtualDirectory parentDir = parentAndName.getKey();
            String fileName = parentAndName.getValue();

            FileSystemNode node = parentDir.findNode(fileName);
            VirtualFile file;

            if (node == null) {
                // File does not exist, create it
                file = new VirtualFile(fileName, parentDir, currentUser);
                parentDir.addNode(currentUser, file); // addNode performs permission and existence checks
                System.out.println("File '" + path + "' created and content written.");
            } else if (node instanceof VirtualFile) {
                file = (VirtualFile) node;
                System.out.println("Content " + (append ? "appended to" : "written to") + " file '" + path + "'.");
            } else {
                throw new InvalidPathException("Cannot write to a directory: '" + path + "'");
            }

            if (append) {
                file.append(currentUser, content);
            } else {
                file.write(currentUser, content);
            }
        } catch (PermissionDeniedException | FileNotFoundException | InvalidPathException | AlreadyExistsException e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    /**
     * Removes a file or an empty directory.
     *
     * @param path The path to the file or directory to remove.
     */
    public void rm(String path) {
        try {
            Pair<VirtualDirectory, String> parentAndName = getParentAndName(path);
            VirtualDirectory parentDir = parentAndName.getKey();
            String nodeName = parentAndName.getValue();

            FileSystemNode nodeToRemove = parentDir.findNode(nodeName);
            if (nodeToRemove == null) {
                throw new FileNotFoundException("Cannot remove: '" + path + "' not found.");
            }

            if (nodeToRemove instanceof VirtualDirectory && !((VirtualDirectory) nodeToRemove).isEmpty()) {
                throw new IllegalArgumentException("Cannot remove non-empty directory: '" + path + "'.");
            }

            parentDir.removeNode(currentUser, nodeName); // removeNode performs permission checks
            System.out.println("Removed '" + path + "'.");
        } catch (PermissionDeniedException | FileNotFoundException | InvalidPathException | IllegalArgumentException e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    /**
     * Moves or renames a file or directory.
     *
     * @param sourcePath      The path to the item to move.
     * @param destinationPath The new path/name for the item.
     */
    public void mv(String sourcePath, String destinationPath) {
        try {
            // Resolve source node
            FileSystemNode sourceNode = resolvePath(sourcePath, false);
            if (sourceNode == null) {
                throw new FileNotFoundException("Source not found: '" + sourcePath + "'");
            }

            // Get source parent
            VirtualDirectory sourceParent = sourceNode.getParent();
            // Check write permission on source parent to remove the node
            if (!sourceParent.canWrite(currentUser)) {
                throw new PermissionDeniedException("Permission denied: Cannot modify source directory '" + sourceParent.getFullPath() + "'");
            }

            // Determine destination parent and new name
            Pair<VirtualDirectory, String> destParentAndName = getParentAndName(destinationPath);
            VirtualDirectory destParent = destParentAndName.getKey();
            String newName = destParentAndName.getValue();

            // Check write permission on destination parent to add the node
            if (!destParent.canWrite(currentUser)) {
                throw new PermissionDeniedException("Permission denied: Cannot modify destination directory '" + destParent.getFullPath() + "'");
            }
            // Check if target name already exists in destination
            if (destParent.findNode(newName) != null) {
                throw new AlreadyExistsException("Destination '" + destinationPath + "' already exists.");
            }

            // Prevent moving a directory into itself or its descendant
            if (sourceNode instanceof VirtualDirectory && destParent.getFullPath().startsWith(((VirtualDirectory) sourceNode).getFullPath())) {
                 throw new IllegalArgumentException("Cannot move a directory into itself or its descendant.");
            }

            // Perform the move: remove from old parent, rename, add to new parent
            sourceParent.removeNode(currentUser, sourceNode.getName());
            sourceNode.setName(newName); // Rename the node
            destParent.addNode(currentUser, sourceNode); // Add to new parent

            System.out.println("Moved '" + sourcePath + "' to '" + destinationPath + "'.");
        } catch (PermissionDeniedException | FileNotFoundException | InvalidPathException | AlreadyExistsException | IllegalArgumentException e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    /**
     * Changes the permissions of a file or directory.
     * Permissions are provided in octal format (e.g., "0755").
     *
     * @param path            The path to the node.
     * @param permissionsOctal A 4-digit octal string (e.g., "0755").
     */
    public void chmod(String path, String permissionsOctal) {
        try {
            FileSystemNode node = resolvePath(path, false);
            if (node == null) {
                throw new FileNotFoundException("Node not found: '" + path + "'");
            }

            // Basic validation for octal string
            if (permissionsOctal.length() != 4 || !permissionsOctal.matches("[0-7]{4}")) {
                System.out.println("Error: Invalid permission string. Use 4 octal digits (e.g., 0755).");
                return;
            }

            // For simplicity, we only consider owner and others in this model.
            // The first digit is special permissions (sticky bit, SUID, SGID),
            // the second is owner, third is group, fourth is others.
            // We'll use the second and fourth digits for owner and others.
            int ownerPerm = Character.getNumericValue(permissionsOctal.charAt(1));
            int othersPerm = Character.getNumericValue(permissionsOctal.charAt(3));

            boolean ownerRead = (ownerPerm & 4) != 0; // 4 = read bit
            boolean ownerWrite = (ownerPerm & 2) != 0; // 2 = write bit
            boolean othersRead = (othersPerm & 4) != 0;
            boolean othersWrite = (othersPerm & 2) != 0;

            node.setPermissions(currentUser, ownerRead, ownerWrite, othersRead, othersWrite);
            System.out.println("Permissions for '" + path + "' set to " + permissionsOctal + " (" + node.getPermissionString() + ").");
        } catch (FileNotFoundException | InvalidPathException | PermissionDeniedException e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    // --- Helper class for returning two values ---
    private static class Pair<K, V> {
        private final K key;
        private final V value;

        public Pair(K key, V value) {
            this.key = key;
            this.value = value;
        }

        public K getKey() {
            return key;
        }

        public V getValue() {
            return value;
        }
    }
}

// --- Main Application for Demonstration ---

/**
 * The entry point for the Virtual File System application.
 * Provides a command-line interface for user interaction.
 */
public class Main {
    public static void main(String[] args) {
        System.out.println("Welcome to the Virtual File System!");
        VirtualFileSystem vfs = new VirtualFileSystem();
        Scanner scanner = new Scanner(System.in);
        String command;

        System.out.println("\nType 'help' for a list of commands.");

        while (true) {
            // Display current user and path in the prompt
            System.out.print(vfs.currentUser.getUsername() + ":" + vfs.currentDirectory.getFullPath() + "$ ");
            command = scanner.nextLine().trim();

            if (command.equalsIgnoreCase("exit")) {
                System.out.println("Exiting Virtual File System. Goodbye!");
                break;
            }

            executeCommand(vfs, command);
        }
        scanner.close();
    }

    /**
     * Parses and executes a command entered by the user.
     *
     * @param vfs         The VirtualFileSystem instance.
     * @param commandLine The full command line string.
     */
    private static void executeCommand(VirtualFileSystem vfs, String commandLine) {
        String[] parts = commandLine.split("\\s+", 2); // Split into command and arguments
        String cmd = parts[0];
        String args = parts.length > 1 ? parts[1] : "";

        switch (cmd) {
            case "help":
                printHelp();
                break;
            case "pwd":
                vfs.pwd();
                break;
            case "ls":
                vfs.ls(args);
                break;
            case "cd":
                vfs.cd(args);
                break;
            case "mkdir":
                vfs.mkdir(args);
                break;
            case "touch":
                vfs.touch(args);
                break;
            case "cat":
                vfs.cat(args);
                break;
            case "echo":
                handleEchoCommand(vfs, args);
                break;
            case "rm":
                vfs.rm(args);
                break;
            case "mv":
                String[] mvArgs = args.split("\\s+", 2);
                if (mvArgs.length == 2) {
                    vfs.mv(mvArgs[0], mvArgs[1]);
                } else {
                    System.out.println("Usage: mv <source_path> <destination_path>");
                }
                break;
            case "chmod":
                String[] chmodArgs = args.split("\\s+", 2);
                if (chmodArgs.length == 2) {
                    vfs.chmod(chmodArgs[0], chmodArgs[1]); // chmod <permissions> <path>
                } else {
                    System.out.println("Usage: chmod <permissions_octal> <path>");
                }
                break;
            case "useradd":
                String[] userAddArgs = args.split("\\s+", 2);
                if (userAddArgs.length == 2) {
                    vfs.createUser(userAddArgs[0], userAddArgs[1]);
                } else {
                    System.out.println("Usage: useradd <username> <password>");
                }
                break;
            case "login":
                String[] loginArgs = args.split("\\s+", 2);
                if (loginArgs.length == 2) {
                    vfs.loginUser(loginArgs[0], loginArgs[1]);
                } else {
                    System.out.println("Usage: login <username> <password>");
                }
                break;
            default:
                System.out.println("Unknown command: " + cmd + ". Type 'help' for a list of commands.");
                break;
        }
    }

    /**
     * Handles the 'echo' command, parsing content and redirection operators ('>' for overwrite, '>>' for append).
     *
     * @param vfs  The VirtualFileSystem instance.
     * @param args The arguments string for the echo command.
     */
    private static void handleEchoCommand(VirtualFileSystem vfs, String args) {
        int appendIndex = args.indexOf(">>");
        int redirectIndex = args.indexOf(">");

        String content;
        String path;
        boolean appendMode = false;

        if (appendIndex != -1) { // Append mode (e.g., echo "text" >> file.txt)
            content = args.substring(0, appendIndex).trim();
            path = args.substring(appendIndex + 2).trim();
            appendMode = true;
        } else if (redirectIndex != -1) { // Overwrite mode (e.g., echo "text" > file.txt)
            content = args.substring(0, redirectIndex).trim();
            path = args.substring(redirectIndex + 1).trim();
        } else {
            System.out.println("Usage: echo \"<content>\" > <file_path> or echo \"<content>\" >> <file_path>");
            return;
        }

        // Remove quotes from content if present
        if (content.startsWith("\"") && content.endsWith("\"") && content.length() > 1) {
            content = content.substring(1, content.length() - 1);
        }

        vfs.echo(content, path, appendMode);
    }

    /**
     * Prints a list of available commands and their basic usage.
     */
    private static void printHelp() {
        System.out.println("\n--- Virtual File System Commands ---");
        System.out.println("pwd                          - Print working directory");
        System.out.println("ls [path]                    - List contents of directory");
        System.out.println("cd <path>                    - Change current directory");
        System.out.println("mkdir <path>                 - Create a new directory");
        System.out.println("touch <path>                 - Create an empty file or update timestamp");
        System.out.println("cat <file_path>              - Display file content");
        System.out.println("echo \"<content>\" > <file_path>  - Write/overwrite content to a file");
        System.out.println("echo \"<content>\" >> <file_path> - Append content to a file");
        System.out.println("rm <path>                    - Remove a file or empty directory");
        System.out.println("mv <source_path> <dest_path> - Move/rename a file or directory");
        System.out.println("chmod <permissions> <path>   - Change permissions (e.g., 0755)");
        System.out.println("useradd <username> <password>- Create a new user");
        System.out.println("login <username> <password>  - Log in as a different user");
        System.out.println("exit                         - Exit the file system");
        System.out.println("------------------------------------");
    }
}