import org.yaml.snakeyaml.Yaml;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Map;

public class SiemensConfigLoader {

    private String dbUrl;
    private String dbUser;
    private String dbPassword;

    public void loadConfig(String filePath) throws Exception {
        Yaml yaml = new Yaml();
        try (InputStream in = Files.newInputStream(Paths.get(filePath))) {
            Map<String, Object> data = yaml.load(in);
            Map<String, String> dbMap = (Map<String, String>) data.get("database");

            // Merge Logic: Environment Variable > YAML Value
            this.dbUrl = getEnvOrConfig("DB_URL", dbMap.get("url"));
            this.dbUser = getEnvOrConfig("DB_USER", dbMap.get("username"));
            this.dbPassword = getEnvOrConfig("DB_PASSWORD", dbMap.get("password"));
        }
    }

    private String getEnvOrConfig(String envKey, String configValue) {
        String envValue = System.getenv(envKey);
        return (envValue != null && !envValue.isEmpty()) ? envValue : configValue;
    }

    // Getters for Hibernate initialization...
    public String getDbUrl() { return dbUrl; }
    public String getDbUser() { return dbUser; }
    public String getDbPassword() { return dbPassword; }
}
import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;
import org.hibernate.cfg.Environment;
import java.util.Properties;

public class HibernateUtil {
    private static SessionFactory sessionFactory;

    public static SessionFactory getSessionFactory(SiemensConfigLoader config) {
        if (sessionFactory == null) {
            Configuration configuration = new Configuration();

            Properties settings = new Properties();
            settings.put(Environment.DRIVER, "org.postgresql.Driver");
            settings.put(Environment.URL, config.getDbUrl());
            settings.put(Environment.USER, config.getDbUser());
            settings.put(Environment.PASS, config.getDbPassword());
            
            // HikariCP settings
            settings.put("hibernate.hikari.connectionTimeout", "20000");
            settings.put("hibernate.hikari.minimumIdle", "5");
            settings.put("hibernate.hikari.maximumPoolSize", "15");
            settings.put("hibernate.hikari.idleTimeout", "300000");

            configuration.setProperties(settings);
            // Add your @Entity classes here
            // configuration.addAnnotatedClass(User.class);

            sessionFactory = configuration.buildSessionFactory();
        }
        return sessionFactory;
    }
}