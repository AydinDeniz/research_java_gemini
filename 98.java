import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.stream.StreamSource;
import javax.xml.validation.Schema;
import javax.xml.validation.SchemaFactory;
import javax.xml.validation.Validator;
import java.io.File;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.util.ArrayList;
import java.util.List;

public class InvoiceMicroservice {

    private static final String DB_URL = "jdbc:postgresql://localhost:5432/billing";
    private static final String DB_USER = "user";
    private static final String DB_PASS = "password";

    public static void main(String[] args) {
        String xmlPath = "invoice.xml";
        String xsdPath = "invoice.xsd";

        try {
            if (validateXML(xmlPath, xsdPath)) {
                Invoice invoice = parseInvoice(xmlPath);
                calculateTotals(invoice);
                saveToDatabase(invoice);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static boolean validateXML(String xmlPath, String xsdPath) throws Exception {
        SchemaFactory factory = SchemaFactory.newInstance(XMLConstants.W3C_XML_SCHEMA_NS_URI);
        Schema schema = factory.newSchema(new File(xsdPath));
        Validator validator = schema.newValidator();
        validator.validate(new StreamSource(new File(xmlPath)));
        return true;
    }

    private static Invoice parseInvoice(String xmlPath) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        DocumentBuilder builder = factory.newDocumentBuilder();
        Document doc = builder.parse(new File(xmlPath));

        String id = doc.getElementsByTagName("id").item(0).getTextContent();
        String customer = doc.getElementsByTagName("customer").item(0).getTextContent();
        double taxRate = Double.parseDouble(doc.getElementsByTagName("taxRate").item(0).getTextContent());

        List<Item> items = new ArrayList<>();
        NodeList nodeList = doc.getElementsByTagName("item");
        for (int i = 0; i < nodeList.getLength(); i++) {
            Element el = (Element) nodeList.item(i);
            String name = el.getElementsByTagName("name").item(0).getTextContent();
            double price = Double.parseDouble(el.getElementsByTagName("price").item(0).getTextContent());
            int qty = Integer.parseInt(el.getElementsByTagName("quantity").item(0).getTextContent());
            items.add(new Item(name, price, qty));
        }

        return new Invoice(id, customer, taxRate, items);
    }

    private static void calculateTotals(Invoice invoice) {
        double subtotal = invoice.items.stream()
                .mapToDouble(item -> item.price * item.quantity)
                .sum();
        double taxAmount = subtotal * (invoice.taxRate / 100);
        invoice.total = subtotal + taxAmount;
    }

    private static void saveToDatabase(Invoice invoice) throws Exception {
        try (Connection conn = DriverManager.getConnection(DB_URL, DB_USER, DB_PASS)) {
            String sql = "INSERT INTO invoices (invoice_id, customer, total, tax_rate) VALUES (?, ?, ?, ?)";
            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setString(1, invoice.id);
                pstmt.setString(2, invoice.customer);
                pstmt.setBigDecimal(3, BigDecimal.valueOf(invoice.total));
                pstmt.setBigDecimal(4, BigDecimal.valueOf(invoice.taxRate));
                pstmt.executeUpdate();
            }
        }
    }

    static class Invoice {
        String id;
        String customer;
        double taxRate;
        double total;
        List<Item> items;

        Invoice(String id, String customer, double taxRate, List<Item> items) {
            this.id = id;
            this.customer = customer;
            this.taxRate = taxRate;
            this.items = items;
        }
    }

    static class Item {
        String name;
        double price;
        int quantity;

        Item(String name, double price, int quantity) {
            this.name = name;
            this.price = price;
            this.quantity = quantity;
        }
    }
}