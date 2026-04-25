import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpExchange;

import java.io.*;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.concurrent.Executors;
import java.util.Map;
import java.util.List;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.stream.Collectors;

/**
 * 简单的HTTP服务器，用于提供前端可视化页面
 * 使用Java内置的HttpServer实现轻量级Web服务器
 */
public class SimpleWebServer {
    // 服务器端口号
    private static final int PORT = 8080;
    // Web资源根目录
    private static final String WEB_ROOT = "src/main/resources/web";
    // 用于存储分析数据的静态变量
    private static Map<String, Integer> analysisData;
    // 用于存储统计信息的静态变量
    private static Map<String, Object> statisticsData;

    /**
     * 设置分析数据供API使用
     * @param data 分析得到的参数分布数据
     */
    public static void setAnalysisData(Map<String, Integer> data) {
        analysisData = data;
    }
    
    /**
     * 设置统计信息供API使用
     * @param stats 统计特征数据
     */
    public static void setStatisticsData(Map<String, Object> stats) {
        statisticsData = stats;
    }

    /**
     * 程序主入口
     * @param args 命令行参数
     * @throws IOException IO异常
     */
    public static void main(String[] args) throws IOException {
        // 创建HTTP服务器实例，监听指定端口
        HttpServer server = HttpServer.create(new InetSocketAddress(PORT), 0);
        // 创建请求上下文处理器
        server.createContext("/", new MyHandler());
        server.createContext("/api/data", new DataHandler()); // 添加API端点
        server.createContext("/api/stats", new StatsHandler()); // 添加统计信息API端点
        // 设置线程池
        server.setExecutor(Executors.newFixedThreadPool(10));
        // 启动服务器
        server.start();
        System.out.println("服务器启动，访问地址: http://localhost:" + PORT);
    }

    /**
     * HTTP请求处理器
     * 处理所有HTTP请求并返回相应的内容
     */
    static class MyHandler implements HttpHandler {
        /**
         * 处理HTTP请求
         * @param exchange HTTP交换对象，包含请求和响应信息
         * @throws IOException IO异常
         */
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            // 获取请求URI
            URI uri = exchange.getRequestURI();
            String path = uri.getPath();
            
            // 默认页面处理
            if ("/".equals(path)) {
                path = "/index.html";
            }
            
            // 构建文件路径
            Path filePath = Paths.get(WEB_ROOT + path);
            
            // 检查文件是否存在且不是目录
            if (Files.exists(filePath) && !Files.isDirectory(filePath)) {
                // 根据文件扩展名设置正确的Content-Type
                String contentType = getContentType(filePath.toString());
                exchange.getResponseHeaders().set("Content-Type", contentType);
                // 发送200响应状态码
                exchange.sendResponseHeaders(200, 0);
                
                // 发送文件内容
                try (OutputStream os = exchange.getResponseBody();
                     FileInputStream fis = new FileInputStream(filePath.toFile())) {
                    // 使用缓冲区逐块读取和发送文件内容
                    byte[] buffer = new byte[1024];
                    int count;
                    while ((count = fis.read(buffer)) != -1) {
                        os.write(buffer, 0, count);
                    }
                }
            } else {
                // 文件不存在，返回404错误
                String response = "404 (Not Found)";
                exchange.sendResponseHeaders(404, response.length());
                OutputStream os = exchange.getResponseBody();
                os.write(response.getBytes());
                os.close();
            }
        }
        
        /**
         * 根据文件扩展名获取Content-Type
         * @param filePath 文件路径
         * @return 对应的Content-Type字符串
         */
        private String getContentType(String filePath) {
            if (filePath.endsWith(".html")) {
                return "text/html; charset=UTF-8";
            } else if (filePath.endsWith(".css")) {
                return "text/css; charset=UTF-8";
            } else if (filePath.endsWith(".js")) {
                return "application/javascript; charset=UTF-8";
            } else {
                // 默认二进制流类型
                return "application/octet-stream";
            }
        }
    }
    
    /**
     * API数据处理器
     * 提供模型分析数据的API端点
     */
    static class DataHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            // 设置响应头
            exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
            
            // 检查是否已有分析数据
            if (analysisData == null) {
                // 如果没有分析数据，返回错误信息
                String errorResponse = "{\"error\": \"No analysis data available\"}";
                exchange.sendResponseHeaders(200, errorResponse.getBytes().length);
                OutputStream os = exchange.getResponseBody();
                os.write(errorResponse.getBytes());
                os.close();
                return;
            }
            
            // 构建响应数据
            List<Map<String, Object>> responseData = new ArrayList<>();
            for (Map.Entry<String, Integer> entry : analysisData.entrySet()) {
                Map<String, Object> item = new HashMap<>();
                item.put("range", entry.getKey());
                item.put("count", entry.getValue());
                responseData.add(item);
            }
            
            // 将数据转换为JSON格式
            String jsonResponse = convertToJson(responseData);
            
            // 发送响应
            exchange.sendResponseHeaders(200, jsonResponse.getBytes().length);
            OutputStream os = exchange.getResponseBody();
            os.write(jsonResponse.getBytes());
            os.close();
        }
        
        /**
         * 简单的Java对象到JSON转换
         * @param data 要转换的数据
         * @return JSON格式字符串
         */
        private String convertToJson(List<Map<String, Object>> data) {
            StringBuilder json = new StringBuilder("[");
            for (int i = 0; i < data.size(); i++) {
                Map<String, Object> item = data.get(i);
                json.append("{");
                json.append("\"range\":\"").append(item.get("range")).append("\",");
                json.append("\"count\":").append(item.get("count"));
                json.append("}");
                
                if (i < data.size() - 1) {
                    json.append(",");
                }
            }
            json.append("]");
            return json.toString();
        }
    }
    
    /**
     * 统计信息API处理器
     * 提供模型统计特征的API端点
     */
    static class StatsHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            // 设置响应头
            exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
            
            // 检查是否已有统计信息
            if (statisticsData == null) {
                // 如果没有统计信息，返回错误信息
                String errorResponse = "{\"error\": \"No statistics data available\"}";
                exchange.sendResponseHeaders(200, errorResponse.getBytes().length);
                OutputStream os = exchange.getResponseBody();
                os.write(errorResponse.getBytes());
                os.close();
                return;
            }
            
            // 将统计信息转换为JSON格式
            String jsonResponse = convertStatsToJson(statisticsData);
            
            // 发送响应
            exchange.sendResponseHeaders(200, jsonResponse.getBytes().length);
            OutputStream os = exchange.getResponseBody();
            os.write(jsonResponse.getBytes());
            os.close();
        }
        
        /**
         * 将统计信息转换为JSON格式
         * @param stats 统计信息
         * @return JSON格式字符串
         */
        private String convertStatsToJson(Map<String, Object> stats) {
            StringBuilder json = new StringBuilder("{");
            boolean first = true;
            for (Map.Entry<String, Object> entry : stats.entrySet()) {
                if (!first) {
                    json.append(",");
                }
                json.append("\"").append(entry.getKey()).append("\":");
                Object value = entry.getValue();
                if (value instanceof String) {
                    json.append("\"").append(value).append("\"");
                } else {
                    json.append(value);
                }
                first = false;
            }
            json.append("}");
            return json.toString();
        }
    }
}