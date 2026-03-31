import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.SecureRandom;

public class DynamicHttpClient {

    /**
     * Executes a GET request with an optional custom TrustManager.
     * 
     * @param targetUrl The URL to request.
     * @param trustManagerClassName Fully qualified class name of the X509TrustManager.
     * @return The response body as a String.
     */
    public String executeGetRequest(String targetUrl, String trustManagerClassName) throws Exception {
        HttpClient.Builder clientBuilder = HttpClient.newBuilder();

        if (trustManagerClassName != null && !trustManagerClassName.isEmpty()) {
            System.out.println("Loading custom TrustManager: " + trustManagerClassName);
            
            // 1. Use Reflection to load the class
            Class<?> clazz = Class.forName(trustManagerClassName);
            
            // 2. Instantiate the TrustManager
            // Note: The class must have a no-args constructor
            Object instance = clazz.getDeclaredConstructor().newInstance();

            if (instance instanceof X509TrustManager) {
                X509TrustManager customTM = (X509TrustManager) instance;
                
                // 3. Initialize SSLContext with the custom TrustManager
                SSLContext sslContext = SSLContext.getInstance("TLS");
                sslContext.init(null, new TrustManager[]{customTM}, new SecureRandom());
                
                clientBuilder.sslContext(sslContext);
            } else {
                throw new IllegalArgumentException("Provided class does not implement X509TrustManager");
            }
        }

        // 4. Build the client and send the request
        HttpClient client = clientBuilder.build();
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(targetUrl))
                .GET()
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        return response.body();
    }

    public static void main(String[] args) {
        DynamicHttpClient utility = new DynamicHttpClient();
        try {
            // Example 1: Standard request (uses default system trust store)
            String result1 = utility.executeGetRequest("https://www.siemens.com", null);
            System.out.println("Standard Request Success!");

            // Example 2: Request with a custom TrustManager
            // Replace "com.example.MyCustomTrustManager" with your actual class path
            // String result2 = utility.executeGetRequest("https://internal-service.local", "com.example.MyCustomTrustManager");
            
        } catch (Exception e) {
            System.err.println("Error executing request: " + e.getMessage());
            e.printStackTrace();
        }
    }
}