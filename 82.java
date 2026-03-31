import edu.stanford.nlp.pipeline.*;
import edu.stanford.nlp.ling.CoreAnnotations;
import edu.stanford.nlp.sentiment.SentimentCoreAnnotations;
import edu.stanford.nlp.util.CoreMap;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;
import java.util.Properties;

@Service
public class SentimentService {

    private StanfordCoreNLP pipeline;

    @PostConstruct
    public void init() {
        Properties props = new Properties();
        props.setProperty("annotators", "tokenize, ssplit, pos, parse, sentiment");
        this.pipeline = new StanfordCoreNLP(props);
    }

    public int analyze(String text) {
        if (text == null || text.isEmpty()) return 2; // Neutral default

        Annotation annotation = pipeline.process(text);
        int mainSentiment = 0;
        int longestSentence = 0;

        for (CoreMap sentence : annotation.get(CoreAnnotations.SentencesAnnotation.class)) {
            String sentiment = sentence.get(SentimentCoreAnnotations.SentimentClass.class);
            int sentimentScore = findScore(sentiment);
            
            // We weigh the sentiment by the length of the sentence
            int partLength = sentence.toString().length();
            if (partLength > longestSentence) {
                mainSentiment = sentimentScore;
                longestSentence = partLength;
            }
        }
        return mainSentiment;
    }

    private int findScore(String sentiment) {
        return switch (sentiment) {
            case "Very Positive" -> 4;
            case "Positive" -> 3;
            case "Neutral" -> 2;
            case "Negative" -> 1;
            case "Very Negative" -> 0;
            default -> 2;
        };
    }
}
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import javax.persistence.*;
import java.util.List;

@Entity
class Feedback {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String userName;
    private String comment;
    private int sentimentScore;

    // Getters and Setters
    public void setUserName(String name) { this.userName = name; }
    public void setComment(String comment) { this.comment = comment; }
    public void setSentimentScore(int score) { this.sentimentScore = score; }
    public String getComment() { return comment; }
    public int getSentimentScore() { return sentimentScore; }
}

interface FeedbackRepository extends org.springframework.data.jpa.repository.JpaRepository<Feedback, Long> {}

@Controller
@RequestMapping("/feedback")
public class FeedbackController {

    @Autowired private FeedbackRepository repository;
    @Autowired private SentimentService sentimentService;

    @GetMapping
    public String showForm(Model model) {
        model.addAttribute("feedbacks", repository.findAll());
        return "feedback-form";
    }

    @PostMapping("/submit")
    public String submitFeedback(@RequestParam String userName, @RequestParam String comment) {
        Feedback feedback = new Feedback();
        feedback.setUserName(userName);
        feedback.setComment(comment);
        
        // Analyze sentiment before saving
        int score = sentimentService.analyze(comment);
        feedback.setSentimentScore(score);
        
        repository.save(feedback);
        return "redirect:/feedback";
    }
}