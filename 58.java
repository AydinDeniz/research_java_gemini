// --- src/main/java/com/siemens/gpt/orchestration/model/CloudProviderType.java ---
package com.siemens.gpt.orchestration.model;

public enum CloudProviderType {
    AWS, AZURE, GCP
}

// --- src/main/java/com/siemens/gpt/orchestration/model/CloudInstance.java ---
package com.siemens.gpt.orchestration.model;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;

public class CloudInstance {
    private static final AtomicLong ID_COUNTER = new AtomicLong();
    private final String id;
    private final CloudProviderType provider;
    private final String region;
    private final String instanceType;
    private final LocalDateTime creationTime;
    private volatile boolean running; // Volatile for visibility across threads

    public CloudInstance(CloudProviderType provider, String region, String instanceType) {
        this.id = "instance-" + ID_COUNTER.incrementAndGet();
        this.provider = provider;
        this.region = region;
        this.instanceType = instanceType;
        this.creationTime = LocalDateTime.now();
        this.running = true;
    }

    public String getId() { return id; }
    public CloudProviderType getProvider() { return provider; }
    public String getRegion() { return region; }
    public String getInstanceType() { return instanceType; }
    public LocalDateTime getCreationTime() { return creationTime; }
    public boolean isRunning() { return running; }
    public void setRunning(boolean running) { this.running = running; }

    @Override
    public String toString() {
        return String.format("Instance[ID:%s, Provider:%s, Region:%s, Type:%s, Running:%b]",
                id, provider, region, instanceType, running);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        CloudInstance that = (CloudInstance) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}

// --- src/main/java/com/siemens/gpt/orchestration/model/ServiceDeployment.java ---
package com.siemens.gpt.orchestration.model;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;

public class ServiceDeployment {
    private static final AtomicLong ID_COUNTER = new AtomicLong();

    private final String id;
    private final String serviceName;
    private final String version;
    private CloudInstance deployedOn; // The instance this service is running on
    private final LocalDateTime deploymentTime;
    private volatile boolean healthy; // Volatile for visibility across threads

    public ServiceDeployment(String serviceName, String version, CloudInstance deployedOn) {
        this.id = "deployment-" + ID_COUNTER.incrementAndGet();
        this.serviceName = serviceName;
        this.version = version;
        this.deployedOn = deployedOn;
        this.deploymentTime = LocalDateTime.now();
        this.healthy = true;
    }

    public String getId() { return id; }
    public String getServiceName() { return serviceName; }
    public String getVersion() { return version; }
    public CloudInstance getDeployedOn() { return deployedOn; }
    public LocalDateTime getDeploymentTime() { return deploymentTime; }
    public boolean isHealthy() { return healthy; }

    public void setDeployedOn(CloudInstance deployedOn) {
        this.deployedOn = deployedOn;
    }

    public void setHealthy(boolean healthy) {
        this.healthy = healthy;
    }

    @Override
    public String toString() {
        return String.format("Deployment[ID:%s, Service:%s, Version:%s, On:%s, Healthy:%b]",
                id, serviceName, version, deployedOn != null ? deployedOn.getId() : "N/A", healthy);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ServiceDeployment that = (ServiceDeployment) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}

// --- src/main/java/com/siemens/gpt/orchestration/model/ResourceMetrics.java ---
package com.siemens.gpt.orchestration.model;

import java.time.LocalDateTime;

public class ResourceMetrics {
    private final String instanceId;
    private final double cpuUtilization; // 0-100%
    private final double memoryUtilization; // 0-100%
    private final long networkInBps; // Bytes per second
    private final long networkOutBps; // Bytes per second
    private final int activeConnections;
    private final LocalDateTime timestamp;

    public ResourceMetrics(String instanceId, double cpuUtilization, double memoryUtilization,
                           long networkInBps, long networkOutBps, int activeConnections) {
        this.instanceId = instanceId;
        this.cpuUtilization = cpuUtilization;
        this.memoryUtilization = memoryUtilization;
        this.networkInBps = networkInBps;
        this.networkOutBps = networkOutBps;
        this.activeConnections = activeConnections;
        this.timestamp = LocalDateTime.now();
    }

    public String getInstanceId() { return instanceId; }
    public double getCpuUtilization() { return cpuUtilization; }
    public double getMemoryUtilization() { return memoryUtilization; }
    public long getNetworkInBps() { return networkInBps; }
    public long getNetworkOutBps() { return networkOutBps; }
    public int getActiveConnections() { return activeConnections; }
    public LocalDateTime getTimestamp() { return timestamp; }

    @Override
    public String toString() {
        return String.format("Metrics[Instance:%s, CPU:%.1f%%, Mem:%.1f%%, Conn:%d, Time:%s]",
                instanceId, cpuUtilization, memoryUtilization, activeConnections, timestamp.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss")));
    }
}

// --- src/main/java/com/siemens/gpt/orchestration/model/DeploymentPolicy.java ---
package com.siemens.gpt.orchestration.model;

import java.util.Set;

/**
 * Represents a user-defined policy for a microservice deployment.
 */
public class DeploymentPolicy {
    private final String serviceName;
    private int minInstances;
    private int maxInstances;
    private double targetCpuUtilization; // For auto-scaling
    private Set<CloudProviderType> preferredProviders;
    private String preferredRegion;
    private double maxCostPerMonth; // Budget constraint
    private boolean enableFailover;

    public DeploymentPolicy(String serviceName, int minInstances, int maxInstances, double targetCpuUtilization,
                            Set<CloudProviderType> preferredProviders, String preferredRegion,
                            double maxCostPerMonth, boolean enableFailover) {
        this.serviceName = serviceName;
        this.minInstances = minInstances;
        this.maxInstances = maxInstances;
        this.targetCpuUtilization = targetCpuUtilization;
        this.preferredProviders = preferredProviders;
        this.preferredRegion = preferredRegion;
        this.maxCostPerMonth = maxCostPerMonth;
        this.enableFailover = enableFailover;
    }

    public String getServiceName() { return serviceName; }
    public int getMinInstances() { return minInstances; }
    public int getMaxInstances() { return maxInstances; }
    public double getTargetCpuUtilization() { return targetCpuUtilization; }
    public Set<CloudProviderType> getPreferredProviders() { return preferredProviders; }
    public String getPreferredRegion() { return preferredRegion; }
    public double getMaxCostPerMonth() { return maxCostPerMonth; }
    public boolean isEnableFailover() { return enableFailover; }

    public void setMinInstances(int minInstances) { this.minInstances = minInstances; }
    public void setMaxInstances(int maxInstances) { this.maxInstances = maxInstances; }
    public void setTargetCpuUtilization(double targetCpuUtilization) { this.targetCpuUtilization = targetCpuUtilization; }
    public void setPreferredProviders(Set<CloudProviderType> preferredProviders) { this.preferredProviders = preferredProviders; }
    public void setPreferredRegion(String preferredRegion) { this.preferredRegion = preferredRegion; }
    public void setMaxCostPerMonth(double maxCostPerMonth) { this.maxCostPerMonth = maxCostPerMonth; }
    public void setEnableFailover(boolean enableFailover) { this.enableFailover = enableFailover; }

    @Override
    public String toString() {
        return String.format("Policy[Service:%s, Min:%d, Max:%d, TargetCPU:%.1f%%, Providers:%s, Region:%s, MaxCost:%.2f, Failover:%b]",
                serviceName, minInstances, maxInstances, targetCpuUtilization, preferredProviders, preferredRegion, maxCostPerMonth, enableFailover);
    }
}

// --- src/main/java/com/siemens/gpt/orchestration/cloud/CloudProviderClient.java ---
package com.siemens.gpt.orchestration.cloud;

import com.siemens.gpt.orchestration.model.CloudInstance;
import com.siemens.gpt.orchestration.model.CloudProviderType;

import java.util.Optional;

public interface CloudProviderClient {
    CloudProviderType getType();
    String getName();
    double getHourlyCostPerInstance(String instanceType); // Simulated cost
    Optional<CloudInstance> createInstance(String region, String instanceType);
    boolean deleteInstance(String instanceId);
    boolean deployService(String instanceId, String serviceName, String serviceVersion);
    boolean undeployService(String instanceId, String serviceName);
    // Add more cloud-specific operations as needed
}

// --- src/main/java/com/siemens/gpt/orchestration/cloud/AwsClientImpl.java ---
package com.siemens.gpt.orchestration.cloud;

import com.siemens.gpt.orchestration.model.CloudInstance;
import com.siemens.gpt.orchestration.model.CloudProviderType;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

@Component
public class AwsClientImpl implements CloudProviderClient {
    private final Random random = new Random();
    private final Map<String, CloudInstance> activeInstances = new ConcurrentHashMap<>();
    private final Map<String, Double> instanceCosts = Map.of(
            "t2.micro", 0.0116,
            "m5.large", 0.096,
            "c5.xlarge", 0.17
    );

    @Override
    public CloudProviderType getType() { return CloudProviderType.AWS; }

    @Override
    public String getName() { return "Amazon Web Services"; }

    @Override
    public double getHourlyCostPerInstance(String instanceType) {
        return instanceCosts.getOrDefault(instanceType, 0.1); // Default cost if type not found
    }

    @Override
    public Optional<CloudInstance> createInstance(String region, String instanceType) {
        System.out.printf("[AWS] Creating instance of type %s in %s...%n", instanceType, region);
        try {
            TimeUnit.MILLISECONDS.sleep(500 + random.nextInt(1000)); // Simulate network latency/provisioning
            if (random.nextDouble() < 0.1) { // 10% chance of failure
                System.err.printf("[AWS] Failed to create instance of type %s in %s.%n", instanceType, region);
                return Optional.empty();
            }
            CloudInstance instance = new CloudInstance(CloudProviderType.AWS, region, instanceType);
            activeInstances.put(instance.getId(), instance);
            System.out.printf("[AWS] Instance %s created successfully.%n", instance.getId());
            return Optional.of(instance);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        }
    }

    @Override
    public boolean deleteInstance(String instanceId) {
        System.out.printf("[AWS] Deleting instance %s...%n", instanceId);
        try {
            TimeUnit.MILLISECONDS.sleep(300 + random.nextInt(700));
            if (random.nextDouble() < 0.05) { // 5% chance of failure
                System.err.printf("[AWS] Failed to delete instance %s.%n", instanceId);
                return false;
            }
            activeInstances.remove(instanceId);
            System.out.printf("[AWS] Instance %s deleted successfully.%n", instanceId);
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    @Override
    public boolean deployService(String instanceId, String serviceName, String serviceVersion) {
        System.out.printf("[AWS] Deploying service %s:%s on instance %s...%n", serviceName, serviceVersion, instanceId);
        try {
            TimeUnit.MILLISECONDS.sleep(200 + random.nextInt(500));
            if (random.nextDouble() < 0.08) { // 8% chance of failure
                System.err.printf("[AWS] Failed to deploy service %s on instance %s.%n", serviceName, instanceId);
                return false;
            }
            System.out.printf("[AWS] Service %s:%s deployed successfully on instance %s.%n", serviceName, serviceVersion, instanceId);
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    @Override
    public boolean undeployService(String instanceId, String serviceName) {
        System.out.printf("[AWS] Undeploying service %s from instance %s...%n", serviceName, instanceId);
        try {
            TimeUnit.MILLISECONDS.sleep(100 + random.nextInt(300));
            System.out.printf("[AWS] Service %s undeployed successfully from instance %s.%n", serviceName, instanceId);
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}

// --- src/main/java/com/siemens/gpt/orchestration/cloud/AzureClientImpl.java ---
package com.siemens.gpt.orchestration.cloud;

import com.siemens.gpt.orchestration.model.CloudInstance;
import com.siemens.gpt.orchestration.model.CloudProviderType;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

@Component
public class AzureClientImpl implements CloudProviderClient {
    private final Random random = new Random();
    private final Map<String, CloudInstance> activeInstances = new ConcurrentHashMap<>();
    private final Map<String, Double> instanceCosts = Map.of(
            "B1s", 0.012,
            "D2s_v3", 0.098,
            "F4s_v2", 0.18
    );

    @Override
    public CloudProviderType getType() { return CloudProviderType.AZURE; }

    @Override
    public String getName() { return "Microsoft Azure"; }

    @Override
    public double getHourlyCostPerInstance(String instanceType) {
        return instanceCosts.getOrDefault(instanceType, 0.11);
    }

    @Override
    public Optional<CloudInstance> createInstance(String region, String instanceType) {
        System.out.printf("[Azure] Creating instance of type %s in %s...%n", instanceType, region);
        try {
            TimeUnit.MILLISECONDS.sleep(600 + random.nextInt(1200));
            if (random.nextDouble() < 0.12) {
                System.err.printf("[Azure] Failed to create instance of type %s in %s.%n", instanceType, region);
                return Optional.empty();
            }
            CloudInstance instance = new CloudInstance(CloudProviderType.AZURE, region, instanceType);
            activeInstances.put(instance.getId(), instance);
            System.out.printf("[Azure] Instance %s created successfully.%n", instance.getId());
            return Optional.of(instance);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        }
    }

    @Override
    public boolean deleteInstance(String instanceId) {
        System.out.printf("[Azure] Deleting instance %s...%n", instanceId);
        try {
            TimeUnit.MILLISECONDS.sleep(350 + random.nextInt(800));
            if (random.nextDouble() < 0.06) {
                System.err.printf("[Azure] Failed to delete instance %s.%n", instanceId);
                return false;
            }
            activeInstances.remove(instanceId);
            System.out.printf("[Azure] Instance %s deleted successfully.%n", instanceId);
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    @Override
    public boolean deployService(String instanceId, String serviceName, String serviceVersion) {
        System.out.printf("[Azure] Deploying service %s:%s on instance %s...%n", serviceName, serviceVersion, instanceId);
        try {
            TimeUnit.MILLISECONDS.sleep(250 + random.nextInt(600));
            if (random.nextDouble() < 0.09) {
                System.err.printf("[Azure] Failed to deploy service %s on instance %s.%n", serviceName, instanceId);
                return false;
            }
            System.out.printf("[Azure] Service %s:%s deployed successfully on instance %s.%n", serviceName, serviceVersion, instanceId);
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    @Override
    public boolean undeployService(String instanceId, String serviceName) {
        System.out.printf("[Azure] Undeploying service %s from instance %s...%n", serviceName, instanceId);
        try {
            TimeUnit.MILLISECONDS.sleep(120 + random.nextInt(350));
            System.out.printf("[Azure] Service %s undeployed successfully from instance %s.%n", serviceName, instanceId);
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}

// --- src/main/java/com/siemens/gpt/orchestration/cloud/GcpClientImpl.java ---
package com.siemens.gpt.orchestration.cloud;

import com.siemens.gpt.orchestration.model.CloudInstance;
import com.siemens.gpt.orchestration.model.CloudProviderType;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

@Component
public class GcpClientImpl implements CloudProviderClient {
    private final Random random = new Random();
    private final Map<String, CloudInstance> activeInstances = new ConcurrentHashMap<>();
    private final Map<String, Double> instanceCosts = Map.of(
            "e2-micro", 0.010,
            "n1-standard-2", 0.090,
            "c2-standard-4", 0.16
    );

    @Override
    public CloudProviderType getType() { return CloudProviderType.GCP; }

    @Override
    public String getName() { return "Google Cloud Platform"; }

    @Override
    public double getHourlyCostPerInstance(String instanceType) {
        return instanceCosts.getOrDefault(instanceType, 0.095);
    }

    @Override
    public Optional<CloudInstance> createInstance(String region, String instanceType) {
        System.out.printf("[GCP] Creating instance of type %s in %s...%n", instanceType, region);
        try {
            TimeUnit.MILLISECONDS.sleep(400 + random.nextInt(900));
            if (random.nextDouble() < 0.09) {
                System.err.printf("[GCP] Failed to create instance of type %s in %s.%n", instanceType, region);
                return Optional.empty();
            }
            CloudInstance instance = new CloudInstance(CloudProviderType.GCP, region, instanceType);
            activeInstances.put(instance.getId(), instance);
            System.out.printf("[GCP] Instance %s created successfully.%n", instance.getId());
            return Optional.of(instance);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        }
    }

    @Override
    public boolean deleteInstance(String instanceId) {
        System.out.printf("[GCP] Deleting instance %s...%n", instanceId);
        try {
            TimeUnit.MILLISECONDS.sleep(250 + random.nextInt(600));
            if (random.nextDouble() < 0.04) {
                System.err.printf("[GCP] Failed to delete instance %s.%n", instanceId);
                return false;
            }
            activeInstances.remove(instanceId);
            System.out.printf("[GCP] Instance %s deleted successfully.%n", instanceId);
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    @Override
    public boolean deployService(String instanceId, String serviceName, String serviceVersion) {
        System.out.printf("[GCP] Deploying service %s:%s on instance %s...%n", serviceName, serviceVersion, instanceId);
        try {
            TimeUnit.MILLISECONDS.sleep(180 + random.nextInt(450));
            if (random.nextDouble() < 0.07) {
                System.err.printf("[GCP] Failed to deploy service %s on instance %s.%n", serviceName, instanceId);
                return false;
            }
            System.out.printf("[GCP] Service %s:%s deployed successfully on instance %s.%n", serviceName, serviceVersion, instanceId);
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    @Override
    public boolean undeployService(String instanceId, String serviceName) {
        System.out.printf("[GCP] Undeploying service %s from instance %s...%n", serviceName, instanceId);
        try {
            TimeUnit.MILLISECONDS.sleep(90 + random.nextInt(250));
            System.out.printf("[GCP] Service %s undeployed successfully from instance %s.%n", serviceName, instanceId);
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}

// --- src/main/java/com/siemens/gpt/orchestration/orchestration/ResourceManager.java ---
package com.siemens.gpt.orchestration.orchestration;

import com.siemens.gpt.orchestration.model.CloudInstance;
import com.siemens.gpt.orchestration.model.CloudProviderType;
import com.siemens.gpt.orchestration.model.ServiceDeployment;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Component
public class ResourceManager {
    private final Map<String, CloudInstance> allInstances = new ConcurrentHashMap<>(); // Key: Instance ID
    private final Map<String, ServiceDeployment> allDeployments = new ConcurrentHashMap<>(); // Key: Deployment ID

    public void addInstance(CloudInstance instance) {
        allInstances.put(instance.getId(), instance);
        System.out.println("[ResourceManager] Added instance: " + instance.getId());
    }

    public void removeInstance(String instanceId) {
        allInstances.remove(instanceId);
        System.out.println("[ResourceManager] Removed instance: " + instanceId);
    }

    public Optional<CloudInstance> getInstance(String instanceId) {
        return Optional.ofNullable(allInstances.get(instanceId));
    }

    public Collection<CloudInstance> getAllInstances() {
        return Collections.unmodifiableCollection(allInstances.values());
    }

    public List<CloudInstance> getInstancesByProvider(CloudProviderType provider) {
        return allInstances.values().stream()
                .filter(i -> i.getProvider() == provider)
                .collect(Collectors.toList());
    }

    public void addDeployment(ServiceDeployment deployment) {
        allDeployments.put(deployment.getId(), deployment);
        System.out.println("[ResourceManager] Added deployment: " + deployment.getId());
    }

    public void removeDeployment(String deploymentId) {
        allDeployments.remove(deploymentId);
        System.out.println("[ResourceManager] Removed deployment: " + deploymentId);
    }

    public Optional<ServiceDeployment> getDeployment(String deploymentId) {
        return Optional.ofNullable(allDeployments.get(deploymentId));
    }

    public Collection<ServiceDeployment> getAllDeployments() {
        return Collections.unmodifiableCollection(allDeployments.values());
    }

    public List<ServiceDeployment> getDeploymentsForService(String serviceName) {
        return allDeployments.values().stream()
                .filter(d -> d.getServiceName().equals(serviceName))
                .collect(Collectors.toList());
    }

    public List<ServiceDeployment> getDeploymentsOnInstance(String instanceId) {
        return allDeployments.values().stream()
                .filter(d -> d.getDeployedOn() != null && d.getDeployedOn().getId().equals(instanceId))
                .collect(Collectors.toList());
    }
}

// --- src/main/java/com/siemens/gpt/orchestration/orchestration/MonitoringService.java ---
package com.siemens.gpt.orchestration.orchestration;

import com.siemens.gpt.orchestration.model.CloudInstance;
import com.siemens.gpt.orchestration.model.ResourceMetrics;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class MonitoringService {
    private final ResourceManager resourceManager;
    private final Map<String, ResourceMetrics> latestMetrics = new ConcurrentHashMap<>(); // Key: Instance ID
    private final Random random = new Random();

    public MonitoringService(ResourceManager resourceManager) {
        this.resourceManager = resourceManager;
    }

    /**
     * Simulates collecting real-time metrics from all active instances.
     * In a real system, this would query cloud monitoring APIs (CloudWatch, Azure Monitor, Stackdriver).
     */
    public void collectMetrics() {
        for (CloudInstance instance : resourceManager.getAllInstances()) {
            if (instance.isRunning()) {
                double cpu = 10 + random.nextDouble() * 80; // 10-90% CPU
                double memory = 20 + random.nextDouble() * 70; // 20-90% Memory
                long netIn = 1000 + random.nextInt(100000); // 1KB-100KB/s
                long netOut = 1000 + random.nextInt(100000);
                int connections = 5 + random.nextInt(500);

                ResourceMetrics metrics = new ResourceMetrics(instance.getId(), cpu, memory, netIn, netOut, connections);
                latestMetrics.put(instance.getId(), metrics);
                // System.out.println("[Monitoring] Collected: " + metrics); // Too verbose for continuous output
            } else {
                latestMetrics.remove(instance.getId()); // Remove metrics for stopped instances
            }
        }
    }

    public ResourceMetrics getLatestMetrics(String instanceId) {
        return latestMetrics.get(instanceId);
    }
}

// --- src/main/java/com/siemens/gpt/orchestration/orchestration/DemandPredictor.java ---
package com.siemens.gpt.orchestration.orchestration;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class DemandPredictor {
    private final Map<String, Double> predictedDemand = new ConcurrentHashMap<>(); // Key: Service Name
    private final Random random = new Random();

    /**
     * Simulates predicting future demand for a service.
     * In a real system, this would use historical data, time series analysis (ARIMA, Prophet),
     * or machine learning models. Here, it's a simple random fluctuation.
     * @param serviceName The service to predict demand for.
     * @return A predicted demand factor (e.g., 0.8 for lower, 1.2 for higher).
     */
    public double predictDemand(String serviceName) {
        // Simulate demand fluctuation based on a base level and some randomness
        double currentPrediction = predictedDemand.getOrDefault(serviceName, 1.0); // Start with 1.0 (normal demand)
        double fluctuation = (random.nextDouble() * 0.2) - 0.1; // +/- 10% fluctuation
        double newPrediction = Math.max(0.5, Math.min(1.5, currentPrediction + fluctuation)); // Keep between 0.5 and 1.5

        predictedDemand.put(serviceName, newPrediction);
        return newPrediction;
    }
}

// --- src/main/java/com/siemens/gpt/orchestration/orchestration/CostOptimizer.java ---
package com.siemens.gpt.orchestration.orchestration;

import com.siemens.gpt.orchestration.cloud.CloudProviderClient;
import com.siemens.gpt.orchestration.model.CloudProviderType;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class CostOptimizer {
    private final Map<CloudProviderType, CloudProviderClient> cloudClients;
    private final Random random = new Random();

    public CostOptimizer(List<CloudProviderClient> clients) {
        this.cloudClients = clients.stream()
                .collect(Collectors.toMap(CloudProviderClient::getType, client -> client));
    }

    /**
     * Simulates selecting the most cost-effective cloud provider and instance type
     * based on a hypothetical "optimal" instance type for the service.
     * In a real system, this would involve detailed cost models, instance families,
     * reserved instances, spot pricing, etc.
     * @param preferredProviders A set of providers to consider.
     * @return The chosen provider type and instance type.
     */
    public Optional<Map.Entry<CloudProviderType, String>> getOptimalPlacement(Set<CloudProviderType> preferredProviders) {
        CloudProviderType bestProvider = null;
        String bestInstanceType = null;
        double minCost = Double.MAX_VALUE;

        // For simplicity, we assume a "standard" instance type that fits most needs
        // In reality, this would depend on service requirements (CPU, RAM, IO)
        String instanceType = "m5.large"; // AWS equivalent
        if (random.nextBoolean()) instanceType = "D2s_v3"; // Azure equivalent
        if (random.nextBoolean()) instanceType = "n1-standard-2"; // GCP equivalent

        for (CloudProviderType providerType : preferredProviders) {
            CloudProviderClient client = cloudClients.get(providerType);
            if (client != null) {
                double hourlyCost = client.getHourlyCostPerInstance(instanceType);
                // Add some random "discount" to simulate market variations
                hourlyCost *= (1.0 - (random.nextDouble() * 0.05)); // Up to 5% discount

                if (hourlyCost < minCost) {
                    minCost = hourlyCost;
                    bestProvider = providerType;
                    bestInstanceType = instanceType;
                }
            }
        }

        if (bestProvider != null) {
            return Optional.of(Map.entry(bestProvider, bestInstanceType));
        }
        return Optional.empty();
    }
}

// --- src/main/java/com/siemens/gpt/orchestration/orchestration/DeploymentEngine.java ---
package com.siemens.gpt.orchestration.orchestration;

import com.siemens.gpt.orchestration.cloud.CloudProviderClient;
import com.siemens.gpt.orchestration.model.CloudInstance;
import com.siemens.gpt.orchestration.model.CloudProviderType;
import com.siemens.gpt.orchestration.model.ServiceDeployment;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

@Component
public class DeploymentEngine {
    private final ResourceManager resourceManager;
    private final Map<CloudProviderType, CloudProviderClient> cloudClients;
    private final ExecutorService asyncExecutor = Executors.newCachedThreadPool();

    public DeploymentEngine(ResourceManager resourceManager, List<CloudProviderClient> clients) {
        this.resourceManager = resourceManager;
        this.cloudClients = clients.stream()
                .collect(Collectors.toMap(CloudProviderClient::getType, client -> client));
    }

    public CompletableFuture<Optional<ServiceDeployment>> deployService(String serviceName, String serviceVersion,
                                                                        CloudProviderType providerType, String region, String instanceType) {
        return CompletableFuture.supplyAsync(() -> {
            CloudProviderClient client = cloudClients.get(providerType);
            if (client == null) {
                System.err.println("[DeploymentEngine] Error: No client for provider " + providerType);
                return Optional.empty();
            }

            // 1. Create a new instance
            Optional<CloudInstance> instanceOpt = client.createInstance(region, instanceType);
            if (instanceOpt.isEmpty()) {
                System.err.println("[DeploymentEngine] Failed to create instance for " + serviceName);
                return Optional.empty();
            }
            CloudInstance instance = instanceOpt.get();
            resourceManager.addInstance(instance);

            // 2. Deploy the service on the new instance
            if (!client.deployService(instance.getId(), serviceName, serviceVersion)) {
                System.err.println("[DeploymentEngine] Failed to deploy service " + serviceName + " on " + instance.getId() + ". Deleting instance.");
                client.deleteInstance(instance.getId()); // Clean up
                resourceManager.removeInstance(instance.getId());
                return Optional.empty();
            }

            ServiceDeployment deployment = new ServiceDeployment(serviceName, serviceVersion, instance);
            resourceManager.addDeployment(deployment);
            System.out.println("[DeploymentEngine] Successfully deployed " + serviceName + " on " + instance.getId());
            return Optional.of(deployment);
        }, asyncExecutor);
    }

    public CompletableFuture<Boolean> scaleDown(ServiceDeployment deployment) {
        return CompletableFuture.supplyAsync(() -> {
            CloudInstance instance = deployment.getDeployedOn();
            if (instance == null) {
                System.err.println("[DeploymentEngine] Cannot scale down, deployment " + deployment.getId() + " has no associated instance.");
                resourceManager.removeDeployment(deployment.getId()); // Clean up invalid deployment
                return false;
            }

            CloudProviderClient client = cloudClients.get(instance.getProvider());
            if (client == null) {
                System.err.println("[DeploymentEngine] Error: No client for provider " + instance.getProvider());
                return false;
            }

            // 1. Undeploy service
            if (!client.undeployService(instance.getId(), deployment.getServiceName())) {
                System.err.println("[DeploymentEngine] Failed to undeploy service " + deployment.getServiceName() + " from " + instance.getId());
                // Decide if we still want to delete the instance or retry undeploy
                return false;
            }
            resourceManager.removeDeployment(deployment.getId());

            // 2. Delete the instance if no other services are running on it
            if (resourceManager.getDeploymentsOnInstance(instance.getId()).isEmpty()) {
                if (!client.deleteInstance(instance.getId())) {
                    System.err.println("[DeploymentEngine] Failed to delete instance " + instance.getId());
                    return false;
                }
                resourceManager.removeInstance(instance.getId());
            } else {
                System.out.println("[DeploymentEngine] Instance " + instance.getId() + " still has other deployments, not deleting.");
            }
            System.out.println("[DeploymentEngine] Successfully scaled down deployment " + deployment.getId());
            return true;
        }, asyncExecutor);
    }

    public void shutdown() {
        asyncExecutor.shutdown();
        try {
            if (!asyncExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                asyncExecutor.shutdownNow();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            asyncExecutor.shutdownNow();
        }
    }
}

// --- src/main/java/com/siemens/gpt/orchestration/orchestration/FailoverManager.java ---
package com.siemens.gpt.orchestration.orchestration;

import com.siemens.gpt.orchestration.model.ServiceDeployment;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Random;
import java.util.concurrent.TimeUnit;

@Component
public class FailoverManager {
    private final ResourceManager resourceManager;
    private final DeploymentEngine deploymentEngine;
    private final Random random = new Random();

    public FailoverManager(ResourceManager resourceManager, DeploymentEngine deploymentEngine) {
        this.resourceManager = resourceManager;
        this.deploymentEngine = deploymentEngine;
    }

    /**
     * Simulates checking for service failures and initiating recovery.
     * In a real system, this would rely on health checks, monitoring alerts, etc.
     */
    public void detectAndRecoverFailures() {
        for (ServiceDeployment deployment : resourceManager.getAllDeployments()) {
            if (deployment.isHealthy() && random.nextDouble() < 0.05) { // 5% chance of random failure
                System.err.printf("[FailoverManager] Detected failure for service %s on instance %s! Initiating recovery...%n",
                        deployment.getServiceName(), deployment.getDeployedOn().getId());
                deployment.setHealthy(false); // Mark as unhealthy

                // Attempt to recover: redeploy the service
                String serviceName = deployment.getServiceName();
                String serviceVersion = deployment.getVersion();
                String oldInstanceId = deployment.getDeployedOn().getId();
                resourceManager.removeDeployment(deployment.getId()); // Remove the unhealthy deployment

                // For simplicity, we just redeploy on a new instance on the same provider/region
                // A more sophisticated approach would pick a new provider/region
                deploymentEngine.deployService(serviceName, serviceVersion,
                                deployment.getDeployedOn().getProvider(),
                                deployment.getDeployedOn().getRegion(),
                                deployment.getDeployedOn().getInstanceType())
                        .thenAccept(newDeploymentOpt -> {
                            if (newDeploymentOpt.isPresent()) {
                                System.out.printf("[FailoverManager] Successfully recovered service %s. New deployment: %s%n",
                                        serviceName, newDeploymentOpt.get().getId());
                            } else {
                                System.err.printf("[FailoverManager] Failed to recover service %s after failure.%n", serviceName);
                            }
                            // Clean up the old instance if it's no longer hosting anything
                            if (resourceManager.getDeploymentsOnInstance(oldInstanceId).isEmpty()) {
                                resourceManager.getInstance(oldInstanceId).ifPresent(instance -> {
                                    System.out.printf("[FailoverManager] Deleting old failed instance %s.%n", oldInstanceId);
                                    deploymentEngine.cloudClients.get(instance.getProvider()).deleteInstance(oldInstanceId);
                                    resourceManager.removeInstance(oldInstanceId);
                                });
                            }
                        });
            }
        }
    }
}

// --- src/main/java/com/siemens/gpt/orchestration/orchestration/OrchestrationEngine.java ---
package com.siemens.gpt.orchestration.orchestration;

import com.siemens.gpt.orchestration.model.CloudInstance;
import com.siemens.gpt.orchestration.model.CloudProviderType;
import com.siemens.gpt.orchestration.model.DeploymentPolicy;
import com.siemens.gpt.orchestration.model.ResourceMetrics;
import com.siemens.gpt.orchestration.model.ServiceDeployment;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Component
public class OrchestrationEngine {
    private final ResourceManager resourceManager;
    private final MonitoringService monitoringService;
    private final DemandPredictor demandPredictor;
    private final CostOptimizer costOptimizer;
    private final DeploymentEngine deploymentEngine;
    private final FailoverManager failoverManager;

    private final Map<String, DeploymentPolicy> servicePolicies = new ConcurrentHashMap<>(); // Key: Service Name

    public OrchestrationEngine(ResourceManager resourceManager, MonitoringService monitoringService,
                               DemandPredictor demandPredictor, CostOptimizer costOptimizer,
                               DeploymentEngine deploymentEngine, FailoverManager failoverManager) {
        this.resourceManager = resourceManager;
        this.monitoringService = monitoringService;
        this.demandPredictor = demandPredictor;
        this.costOptimizer = costOptimizer;
        this.deploymentEngine = deploymentEngine;
        this.failoverManager = failoverManager;
    }

    public void addDeploymentPolicy(DeploymentPolicy policy) {
        servicePolicies.put(policy.getServiceName(), policy);
        System.out.println("[OrchestrationEngine] Added policy for service: " + policy.getServiceName());
    }

    /**
     * The main orchestration loop. This method is called periodically to assess and adjust the cloud environment.
     */
    public void orchestrate() {
        System.out.println("\n--- Orchestration Cycle Started ---");

        // 1. Collect latest metrics
        monitoringService.collectMetrics();

        // 2. Handle Failovers (if enabled by policy)
        failoverManager.detectAndRecoverFailures();

        // 3. Process each service based on its policy
        for (DeploymentPolicy policy : servicePolicies.values()) {
            System.out.println(String.format("  Processing service: %s (Policy: %s)", policy.getServiceName(), policy));

            List<ServiceDeployment> currentDeployments = resourceManager.getDeploymentsForService(policy.getServiceName());
            long healthyDeployments = currentDeployments.stream().filter(ServiceDeployment::isHealthy).count();

            // 4. Predict Demand
            double predictedDemandFactor = demandPredictor.predictDemand(policy.getServiceName());
            System.out.printf("    Predicted demand for %s: %.2f%n", policy.getServiceName(), predictedDemandFactor);

            // 5. Auto-scaling Logic (based on demand and metrics)
            int desiredInstances = (int) Math.round(policy.getMinInstances() * predictedDemandFactor);
            desiredInstances = Math.max(policy.getMinInstances(), Math.min(policy.getMaxInstances(), desiredInstances));

            // Adjust based on current average CPU utilization (if any healthy instances exist)
            if (healthyDeployments > 0) {
                double totalCpu = currentDeployments.stream()
                        .filter(ServiceDeployment::isHealthy)
                        .map(ServiceDeployment::getDeployedOn)
                        .map(CloudInstance::getId)
                        .map(monitoringService::getLatestMetrics)
                        .filter(metrics -> metrics != null)
                        .mapToDouble(ResourceMetrics::getCpuUtilization)
                        .average()
                        .orElse(0.0);

                System.out.printf("    Current average CPU utilization for %s: %.1f%% (Target: %.1f%%)%n",
                        policy.getServiceName(), totalCpu, policy.getTargetCpuUtilization());

                if (totalCpu > policy.getTargetCpuUtilization() * 1.1 && healthyDeployments < policy.getMaxInstances()) { // 10% buffer
                    desiredInstances = (int) Math.min(policy.getMaxInstances(), healthyDeployments + 1); // Scale up by 1
                    System.out.println("    CPU high, scaling up desired instances to: " + desiredInstances);
                } else if (totalCpu < policy.getTargetCpuUtilization() * 0.9 && healthyDeployments > policy.getMinInstances()) { // 10% buffer
                    desiredInstances = (int) Math.max(policy.getMinInstances(), healthyDeployments - 1); // Scale down by 1
                    System.out.println("    CPU low, scaling down desired instances to: " + desiredInstances);
                }
            }

            System.out.printf("    Current healthy instances: %d, Desired instances: %d%n", healthyDeployments, desiredInstances);

            // 6. Execute Scaling Actions
            if (healthyDeployments < desiredInstances) {
                // Scale Up
                System.out.println(String.format("    Scaling UP %s: Need %d more instances.", policy.getServiceName(), (desiredInstances - healthyDeployments)));
                for (int i = 0; i < (desiredInstances - healthyDeployments); i++) {
                    // 7. Cost Optimization & Placement Strategy
                    Optional<Map.Entry<CloudProviderType, String>> optimalPlacement = costOptimizer.getOptimalPlacement(policy.getPreferredProviders());
                    if (optimalPlacement.isPresent()) {
                        Map.Entry<CloudProviderType, String> placement = optimalPlacement.get();
                        System.out.printf("      Optimal placement for new instance: %s (%s)%n", placement.getKey(), placement.getValue());
                        deploymentEngine.deployService(policy.getServiceName(), "v1.0",
                                placement.getKey(), policy.getPreferredRegion(), placement.getValue());
                    } else {
                        System.err.println("      Could not find optimal placement for " + policy.getServiceName());
                    }
                }
            } else if (healthyDeployments > desiredInstances) {
                // Scale Down
                System.out.println(String.format("    Scaling DOWN %s: Need to remove %d instances.", policy.getServiceName(), (healthyDeployments - desiredInstances)));
                // Find a deployment to remove (e.g., oldest, least utilized)
                currentDeployments.stream()
                        .filter(ServiceDeployment::isHealthy)
                        .limit(healthyDeployments - desiredInstances) // Remove only the excess
                        .forEach(deploymentEngine::scaleDown);
            }
        }
        System.out.println("--- Orchestration Cycle Finished ---\n");
    }

    public void shutdown() {
        deploymentEngine.shutdown();
    }
}

// --- src/main/java/com/siemens/gpt/orchestration/config/AppConfig.java ---
package com.siemens.gpt.orchestration.config;

import com.siemens.gpt.orchestration.cloud.AwsClientImpl;
import com.siemens.gpt.orchestration.cloud.AzureClientImpl;
import com.siemens.gpt.orchestration.cloud.CloudProviderClient;
import com.siemens.gpt.orchestration.cloud.GcpClientImpl;
import com.siemens.gpt.orchestration.orchestration.CostOptimizer;
import com.siemens.gpt.orchestration.orchestration.DemandPredictor;
import com.siemens.gpt.orchestration.orchestration.DeploymentEngine;
import com.siemens.gpt.orchestration.orchestration.FailoverManager;
import com.siemens.gpt.orchestration.orchestration.MonitoringService;
import com.siemens.gpt.orchestration.orchestration.OrchestrationEngine;
import com.siemens.gpt.orchestration.orchestration.ResourceManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class AppConfig {

    @Bean
    public AwsClientImpl awsClient() { return new AwsClientImpl(); }

    @Bean
    public AzureClientImpl azureClient() { return new AzureClientImpl(); }

    @Bean
    public GcpClientImpl gcpClient() { return new GcpClientImpl(); }

    @Bean
    public List<CloudProviderClient> cloudProviderClients(AwsClientImpl awsClient, AzureClientImpl azureClient, GcpClientImpl gcpClient) {
        return List.of(awsClient, azureClient, gcpClient);
    }

    @Bean
    public ResourceManager resourceManager() { return new ResourceManager(); }

    @Bean
    public MonitoringService monitoringService(ResourceManager resourceManager) { return new MonitoringService(resourceManager); }

    @Bean
    public DemandPredictor demandPredictor() { return new DemandPredictor(); }

    @Bean
    public CostOptimizer costOptimizer(List<CloudProviderClient> cloudProviderClients) { return new CostOptimizer(cloudProviderClients); }

    @Bean
    public DeploymentEngine deploymentEngine(ResourceManager resourceManager, List<CloudProviderClient> cloudProviderClients) {
        return new DeploymentEngine(resourceManager, cloudProviderClients);
    }

    @Bean
    public FailoverManager failoverManager(ResourceManager resourceManager, DeploymentEngine deploymentEngine) {
        return new FailoverManager(resourceManager, deploymentEngine);
    }

    @Bean
    public OrchestrationEngine orchestrationEngine(ResourceManager resourceManager, MonitoringService monitoringService,
                                                   DemandPredictor demandPredictor, CostOptimizer costOptimizer,
                                                   DeploymentEngine deploymentEngine, FailoverManager failoverManager) {
        return new OrchestrationEngine(resourceManager, monitoringService, demandPredictor, costOptimizer, deploymentEngine, failoverManager);
    }
}

// --- src/main/java/com/siemens/gpt/orchestration/CloudOrchestrationApp.java ---
package com.siemens.gpt.orchestration;

import com.siemens.gpt.orchestration.config.AppConfig;
import com.siemens.gpt.orchestration.model.CloudProviderType;
import com.siemens.gpt.orchestration.model.DeploymentPolicy;
import com.siemens.gpt.orchestration.orchestration.OrchestrationEngine;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class CloudOrchestrationApp {

    private static final long ORCHESTRATION_INTERVAL_SECONDS = 10; // How often the engine runs its cycle

    public static void main(String[] args) {
        System.out.println("--- Starting Intelligent Cloud Orchestration Platform Simulation ---");

        // Initialize Spring context
        ApplicationContext context = new AnnotationConfigApplicationContext(AppConfig.class);

        // Get the main orchestration engine
        OrchestrationEngine orchestrationEngine = context.getBean(OrchestrationEngine.class);

        // --- Define Deployment Policies for Microservices ---
        orchestrationEngine.addDeploymentPolicy(new DeploymentPolicy(
                "UserService",           // Service Name
                2,                       // Min Instances
                5,                       // Max Instances
                60.0,                    // Target CPU Utilization
                Set.of(CloudProviderType.AWS, CloudProviderType.GCP), // Preferred Providers
                "us-east-1",             // Preferred Region
                200.0,                   // Max Cost per Month ($)
                true                     // Enable Failover
        ));

        orchestrationEngine.addDeploymentPolicy(new DeploymentPolicy(
                "ProductService",
                1,
                3,
                70.0,
                Set.of(CloudProviderType.AZURE),
                "europe-west",
                150.0,
                true
        ));

        orchestrationEngine.addDeploymentPolicy(new DeploymentPolicy(
                "AnalyticsService",
                1,
                1,
                80.0,
                Set.of(CloudProviderType.GCP),
                "asia-southeast-1",
                100.0,
                false // Analytics might not need immediate failover, can be eventually consistent
        ));

        // --- Start the Periodic Orchestration Loop ---
        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
        scheduler.scheduleAtFixedRate(orchestrationEngine::orchestrate,
                0, ORCHESTRATION_INTERVAL_SECONDS, TimeUnit.SECONDS);

        // --- Add a Shutdown Hook for Graceful Termination ---
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("\n--- Shutting down Cloud Orchestration Platform ---");
            scheduler.shutdown();
            try {
                if (!scheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                    scheduler.shutdownNow();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                scheduler.shutdownNow();
            }
            orchestrationEngine.shutdown(); // Shutdown internal executors
            System.out.println("Cloud Orchestration Platform shut down gracefully.");
        }));

        System.out.println("\nPlatform running. Orchestration cycles will appear periodically.");
        System.out.println("Press Ctrl+C to stop the application.");
    }
}