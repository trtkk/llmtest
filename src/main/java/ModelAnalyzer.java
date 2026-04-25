import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 大语言模型参数分析器
 * 用于分析本地模型文件的参数分布
 */
public class ModelAnalyzer {
    
    // 模型名称常量
    private static final String MODEL_NAME = "deepseek-coder:1.3b";
    // Ollama API地址
    private static final String OLLAMA_API_URL = "http://localhost:11434/api";
    
    /**
     * 程序主入口
     * @param args 命令行参数
     */
    public static void main(String[] args) {
        System.out.println("开始分析大语言模型参数分布");
        
        // 检查是否需要启动Web服务器
        if (args.length > 0 && "web".equals(args[0])) {
            try {
                // 启动Web服务器
                SimpleWebServer.main(args);
                return;
            } catch (Exception e) {
                System.err.println("启动Web服务器失败: " + e.getMessage());
                e.printStackTrace();
            }
        }
        
        // 检查是否有SafeTensors文件路径参数
        if (args.length > 0 && !"web".equals(args[0])) {
            try {
                // 获取模型文件路径
                String modelPath = args[0];
                // 分析真实模型
                analyzeRealModel(modelPath);
                return;
            } catch (Exception e) {
                System.err.println("分析真实模型时出错: " + e.getMessage());
                e.printStackTrace();
            }
        }
        
        // 打印使用说明
        System.out.println("用法: ");
        System.out.println("1. 分析模型文件: java ModelAnalyzer <model_file_path>");
        System.out.println("2. 启动Web可视化: java ModelAnalyzer web");
    }
    
    /**
     * 分析真实模型文件
     * @param modelPath 模型文件路径
     * @throws Exception 文件读取或分析过程中可能出现的异常
     */
    public static void analyzeRealModel(String modelPath) throws Exception {
        System.out.println("正在分析真实模型文件: " + modelPath);
        
        // 检查模型文件是否存在
        if (!Files.exists(Paths.get(modelPath))) {
            System.err.println("模型文件不存在: " + modelPath);
            return;
        }
        
        // 读取SafeTensors文件中的参数
        List<Double> parameters = SafeTensorsReader.readParameters(modelPath);
        
        // 检查是否成功读取到参数
        if (parameters.isEmpty()) {
            System.err.println("未能读取到模型参数");
            return;
        }
        
        // 将参数列表转换为数组以提高处理效率
        double[] paramArray = parameters.stream().mapToDouble(Double::doubleValue).toArray();
        
        // 创建分析器实例
        ModelAnalyzer analyzer = new ModelAnalyzer();
        
        // 对参数进行离散化处理
        Map<String, Integer> discreteParams = analyzer.discretizeParameters(paramArray);
        
        // 显示分析结果
        analyzer.displayDistribution(discreteParams);
        
        // 显示参数分布直方图
        analyzer.displayHistogram(discreteParams);
        
        // 设置分析数据到Web服务器
        SimpleWebServer.setAnalysisData(discreteParams);
        
        // 计算并设置统计特征数据
        Map<String, Object> stats = analyzer.calculateStatistics(paramArray);
        SimpleWebServer.setStatisticsData(stats);
        
        // 提示用户如何启动前端可视化
        System.out.println("\n=== 前端可视化 ===");
        System.out.println("运行以下命令启动前端可视化:");
        System.out.println("java ModelAnalyzer web");
        System.out.println("然后访问 http://localhost:8080 查看可视化结果");
    }
    
    /**
     * 将连续参数离散化为bins
     * 根据参数值范围和分布特点选择合适的分箱策略
     * 遵循等宽分箱法，以0.01为间隔划分区间，超出[-0.5,0.5]范围的值归入边界bin
     * @param parameters 待处理的参数数组
     * @return 离散化后的参数分布映射
     */
    public static Map<String, Integer> discretizeParameters(double[] parameters) {
        // 定义bins范围
        // 根据LLM参数的特点，大多数参数值集中在[-0.5, 0.5]范围内
        double binWidth = 0.01;
        Map<String, Integer> bins = new LinkedHashMap<>();
        
        // 初始化bins，按照指定宽度创建区间
        for (double i = -0.5; i <= 0.5; i += binWidth) {
            String binLabel = String.format("[%.2f, %.2f)", i, i + binWidth);
            bins.put(binLabel, 0);
        }
        
        // 添加超出主要范围的参数的bins
        bins.put("<-0.5", 0);
        bins.put(">=0.5", 0);
        
        // 将参数分配到对应的bins中
        for (double param : parameters) {
            String binKey = getBinKey(param, binWidth);
            bins.put(binKey, bins.get(binKey) + 1);
        }
        
        return bins;
    }
    
    /**
     * 根据参数值确定它属于哪个bin
     * @param value 参数值
     * @param binWidth bin宽度
     * @return 参数所属的bin标识
     */
    private static String getBinKey(double value, double binWidth) {
        if (value < -0.5) {
            return "<-0.5";
        } else if (value >= 0.5) {
            return ">=0.5";
        } else {
            // 计算所属的bin
            double lowerBound = Math.floor(value / binWidth) * binWidth;
            return String.format("[%.2f, %.2f)", lowerBound, lowerBound + binWidth);
        }
    }
    
    /**
     * 显示参数分布结果
     * @param distribution 参数分布数据
     */
    public void displayDistribution(Map<String, Integer> distribution) {
        System.out.println("\n=== 参数分布统计 ===");
        System.out.printf("%-15s %10s %10s%n", "参数范围(Bin)", "参数数量", "占比(%)");
        System.out.println("----------------------------------------");
        
        // 计算参数总数
        int totalCount = distribution.values().stream().mapToInt(Integer::intValue).sum();
        
        // 按照参数范围顺序显示bins（手动排序）
        List<String> sortedKeys = new ArrayList<>(distribution.keySet());
        sortedKeys.sort((a, b) -> {
            if (a.equals("<-0.5")) return -1;
            if (b.equals("<-0.5")) return 1;
            if (a.equals(">=0.5")) return 1;
            if (b.equals(">=0.5")) return -1;
            
            // 解析范围下限进行比较
            double aValue = Double.parseDouble(a.substring(1, a.indexOf(",")));
            double bValue = Double.parseDouble(b.substring(1, b.indexOf(",")));
            return Double.compare(aValue, bValue);
        });
        
        // 打印每个bin的统计信息
        for (String key : sortedKeys) {
            int count = distribution.get(key);
            double percentage = (count * 100.0) / totalCount;
            System.out.printf("%-15s %10d %9.2f%%%n", key, count, percentage);
        }
        
        System.out.println("----------------------------------------");
        System.out.printf("%-15s %10d %10s%n", "总计", totalCount, "100.00%");
        
        // 找出参数最多的几个bins
        System.out.println("\n=== 参数最密集的区间 ===");
        distribution.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(5)
                .forEach(entry -> {
                    double percentage = (entry.getValue() * 100.0) / totalCount;
                    System.out.printf("%-15s %10d (%.2f%%)%n", entry.getKey(), entry.getValue(), percentage);
                });
    }
    
    /**
     * 显示参数分布直方图
     * @param distribution 参数分布数据
     */
    public void displayHistogram(Map<String, Integer> distribution) {
        System.out.println("\n=== 参数分布直方图 ===");
        
        // 计算参数总数
        int totalCount = distribution.values().stream().mapToInt(Integer::intValue).sum();
        
        // 按照参数范围顺序显示bins（手动排序）
        List<String> sortedKeys = new ArrayList<>(distribution.keySet());
        sortedKeys.sort((a, b) -> {
            if (a.equals("<-0.5")) return -1;
            if (b.equals("<-0.5")) return 1;
            if (a.equals(">=0.5")) return 1;
            if (b.equals(">=0.5")) return -1;
            
            // 解析范围下限进行比较
            double aValue = Double.parseDouble(a.substring(1, a.indexOf(",")));
            double bValue = Double.parseDouble(b.substring(1, b.indexOf(",")));
            return Double.compare(aValue, bValue);
        });
        
        // 找到最大计数值以用于缩放
        int maxCount = distribution.values().stream().mapToInt(Integer::intValue).max().orElse(1);
        
        // 显示直方图（每20个参数用一个星号表示）
        int scale = Math.max(1, maxCount / 50); 
        
        // 打印每个bin的直方图表示
        for (String key : sortedKeys) {
            int count = distribution.get(key);
            int stars = count / scale;
            
            // 只显示有参数的bins，或者关键区间
            if (count > 0 || key.equals("[-0.01, 0.00)") || key.equals("[0.00, 0.01)")) {
                StringBuilder bar = new StringBuilder();
                for (int i = 0; i < stars; i++) {
                    bar.append("*");
                }
                
                double percentage = (count * 100.0) / totalCount;
                System.out.printf("%-15s [%6.2f%%] |%s%n", key, percentage, bar.toString());
            }
        }
    }
    
    /**
     * 计算参数的统计特征
     * @param params 参数数组
     * @return 统计特征数据
     */
    public Map<String, Object> calculateStatistics(double[] params) {
        Map<String, Object> stats = new HashMap<>();
        
        // 计算基本统计量
        double sum = 0.0;
        double sumSquares = 0.0;
        double min = params[0];
        double max = params[0];
        
        for (double param : params) {
            sum += param;
            sumSquares += param * param;
            if (param < min) min = param;
            if (param > max) max = param;
        }
        
        int n = params.length;
        double mean = sum / n;
        double variance = (sumSquares / n) - (mean * mean);
        double stdDev = Math.sqrt(variance);
        
        // 计算分布形状特征
        double skewness = calculateSkewness(params, mean, stdDev);
        
        // 计算峰度
        double kurtosis = calculateKurtosis(params, mean, stdDev);
        
        // 计算分位数
        double[] sortedParams = params.clone();
        Arrays.sort(sortedParams);
        
        double q25 = getPercentile(sortedParams, 25);
        double q50 = getPercentile(sortedParams, 50); // 中位数
        double q75 = getPercentile(sortedParams, 75);
        
        // 计算峰值位置（最频繁的bin范围）
        String peakBin = findPeakBin(discretizeParameters(params));
        
        // 计算尾部特征（绝对值大于2个标准差的参数比例）
        int tailCount = 0;
        for (double param : params) {
            if (Math.abs(param - mean) > 2 * stdDev) {
                tailCount++;
            }
        }
        double tailPercentage = (tailCount * 100.0) / n;
        
        // 添加统计特征到结果
        stats.put("mean", mean);
        stats.put("stdDev", stdDev);
        stats.put("min", min);
        stats.put("max", max);
        stats.put("variance", variance);
        stats.put("skewness", skewness);
        stats.put("kurtosis", kurtosis);
        stats.put("q25", q25);
        stats.put("q50", q50); // 中位数
        stats.put("q75", q75);
        stats.put("peakBin", peakBin);
        stats.put("tailPercentage", tailPercentage);
        
        return stats;
    }
    
    /**
     * 计算偏度
     * @param params 参数数组
     * @param mean 平均值
     * @param stdDev 标准差
     * @return 偏度值
     */
    private double calculateSkewness(double[] params, double mean, double stdDev) {
        if (stdDev == 0) return 0.0;
        
        double sumCubed = 0.0;
        for (double param : params) {
            double normalized = (param - mean) / stdDev;
            sumCubed += normalized * normalized * normalized;
        }
        
        return sumCubed / params.length;
    }
    
    /**
     * 计算峰度
     * @param params 参数数组
     * @param mean 平均值
     * @param stdDev 标准差
     * @return 峰度值
     */
    private double calculateKurtosis(double[] params, double mean, double stdDev) {
        if (stdDev == 0) return 0.0;
        
        double sumFourth = 0.0;
        for (double param : params) {
            double normalized = (param - mean) / stdDev;
            sumFourth += normalized * normalized * normalized * normalized;
        }
        
        return (sumFourth / params.length) - 3; // 超额峰度
    }
    
    /**
     * 获取百分位数
     * @param sortedArray 已排序的数组
     * @param percentile 百分位数(0-100)
     * @return 百分位数值
     */
    private double getPercentile(double[] sortedArray, int percentile) {
        if (sortedArray.length == 0) return 0.0;
        
        double index = (percentile / 100.0) * (sortedArray.length - 1);
        int lowerIndex = (int) Math.floor(index);
        int upperIndex = (int) Math.ceil(index);
        
        if (lowerIndex == upperIndex) {
            return sortedArray[lowerIndex];
        }
        
        double fraction = index - lowerIndex;
        return sortedArray[lowerIndex] + fraction * (sortedArray[upperIndex] - sortedArray[lowerIndex]);
    }
    
    /**
     * 找到峰值所在的bin
     * @param distribution 参数分布
     * @return 峰值bin的标签
     */
    private String findPeakBin(Map<String, Integer> distribution) {
        String peakBin = "";
        int maxCount = 0;
        
        for (Map.Entry<String, Integer> entry : distribution.entrySet()) {
            if (entry.getValue() > maxCount) {
                maxCount = entry.getValue();
                peakBin = entry.getKey();
            }
        }
        
        return peakBin;
    }
}