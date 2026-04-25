import java.util.Map;

/**
 * Analysis and Web Server Integration Class
 * Complete model analysis and Web visualization service startup in one go
 */
public class AnalysisWebServer {
    public static void main(String[] args) throws Exception {
        if (args.length < 1) {
            System.out.println("Usage: java AnalysisWebServer <model_file_path>");
            System.out.println("Function: Analyze model file and visualize results through Web server");
            return;
        }
        
        String modelPath = args[0];
        
        System.out.println("Starting model analysis and launching Web server...");
        
        // First analyze the model file
        ModelAnalyzer.analyzeRealModel(modelPath);
        
        System.out.println("\nModel analysis completed, starting Web server...");
        System.out.println("Please visit in browser: http://localhost:8080");
        
        // Then start the Web server
        SimpleWebServer.main(new String[]{"web"});
    }
}