import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.yaml.snakeyaml.Yaml;

import java.io.FileInputStream;
import java.io.InputStream;
import java.time.Duration;
import java.util.Collections;
import java.util.Map;
import java.util.Properties;

public class KafkaMessageTransformer {

    private static final String INPUT_TOPIC = "source-events";
    private static final String OUTPUT_TOPIC = "processed-events";
    private static final String CONFIG_FILE = "transform-rules.yaml";

    public static void main(String[] args) {
        Map<String, Object> rules = loadRules(CONFIG_FILE);

        Properties consumerProps = new Properties();
        consumerProps.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, "localhost:9092");
        consumerProps.put(ConsumerConfig.GROUP_ID_CONFIG, "transformation-service");
        consumerProps.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        consumerProps.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        consumerProps.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");

        Properties producerProps = new Properties();
        producerProps.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, "localhost:9092");
        producerProps.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
        producerProps.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());

        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(consumerProps);
             KafkaProducer<String, String> producer = new KafkaProducer<>(producerProps)) {

            consumer.subscribe(Collections.singletonList(INPUT_TOPIC));

            while (true) {
                for (ConsumerRecord<String, String> record : consumer.poll(Duration.ofMillis(500))) {
                    String transformedValue = applyTransformations(record.value(), rules);
                    producer.send(new ProducerRecord<>(OUTPUT_TOPIC, record.key(), transformedValue));
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> loadRules(String path) {
        try (InputStream input = new FileInputStream(path)) {
            Yaml yaml = new Yaml();
            return yaml.loadAs(input, Map.class);
        } catch (Exception e) {
            return Collections.emptyMap();
        }
    }

    private static String applyTransformations(String value, Map<String, Object> rules) {
        String result = value;
        
        if (rules.containsKey("transformations")) {
            Map<String, String> actions = (Map<String, String>) rules.get("transformations");
            
            if ("uppercase".equalsIgnoreCase(actions.get("text_case"))) {
                result = result.toUpperCase();
            }
            
            String prefix = actions.get("prefix");
            if (prefix != null) {
                result = prefix + result;
            }
            
            String suffix = actions.get("suffix");
            if (suffix != null) {
                result = result + suffix;
            }
        }
        
        return result;
    }
}