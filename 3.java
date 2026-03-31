import java.util.ArrayList;
import java.util.List;
import java.lang.reflect.InvocationTargetException;

// Interface defining the contract for all plugins
interface IPlugin {
    String getName();
    void execute();
}

// Concrete plugin implementation A
class MyPluginA implements IPlugin {
    @Override
    public String getName() {
        return "Plugin A";
    }

    @Override
    public void execute() {
        System.out.println("Executing Plugin A: Hello from Plugin A!");
    }
}

// Concrete plugin implementation B
class MyPluginB implements IPlugin {
    @Override
    public String getName() {
        return "Plugin B";
    }

    @Override
    public void execute() {
        System.out.println("Executing Plugin B: Greetings from Plugin B!");
    }
}

// PluginManager responsible for loading and managing plugins
class PluginManager {
    private List<IPlugin> loadedPlugins;

    public PluginManager() {
        this.loadedPlugins = new ArrayList<>();
    }

    // Loads a plugin dynamically by its fully qualified class name
    public void loadPlugin(String className) {
        try {
            // Use reflection to get the Class object
            Class<?> pluginClass = Class.forName(className);

            // Check if the class implements the IPlugin interface
            if (IPlugin.class.isAssignableFrom(pluginClass)) {
                // Instantiate the plugin using its default constructor via reflection
                IPlugin plugin = (IPlugin) pluginClass.getDeclaredConstructor().newInstance();
                loadedPlugins.add(plugin);
                System.out.println("Successfully loaded plugin: " + plugin.getName());
            } else {
                System.err.println("Failed to load plugin: Class '" + className + "' does not implement IPlugin.");
            }
        } catch (ClassNotFoundException e) {
            System.err.println("Failed to load plugin: Class '" + className + "' not found.");
        } catch (InstantiationException | IllegalAccessException | NoSuchMethodException | InvocationTargetException e) {
            System.err.println("Failed to load plugin: Error instantiating '" + className + "'. Details: " + e.getMessage());
        } catch (Exception e) {
            System.err.println("An unexpected error occurred while loading plugin '" + className + "'. Details: " + e.getMessage());
        }
    }

    // Executes all currently loaded plugins
    public void executeAllPlugins() {
        if (loadedPlugins.isEmpty()) {
            System.out.println("\nNo plugins loaded to execute.");
            return;
        }
        System.out.println("\n--- Executing All Loaded Plugins ---");
        for (IPlugin plugin : loadedPlugins) {
            plugin.execute();
        }
        System.out.println("--- Plugin Execution Complete ---");
    }
}

// Main application class to demonstrate the pluggable architecture
public class PluggableArchitectureApp {
    public static void main(String[] args) {
        System.out.println("Starting Pluggable Architecture Application...");

        PluginManager manager = new PluginManager();

        // Attempt to load various plugins dynamically
        manager.loadPlugin("MyPluginA");
        manager.loadPlugin("MyPluginB");
        manager.loadPlugin("NonExistentPlugin"); // This will demonstrate a ClassNotFoundException
        manager.loadPlugin("java.lang.String"); // This will demonstrate a class not implementing IPlugin

        // Execute all successfully loaded plugins
        manager.executeAllPlugins();

        System.out.println("\nApplication finished.");
    }
}