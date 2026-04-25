import java.util.List;

/**
 * 专门用于分析本地模型文件的类
 * 提供简化的接口来分析SafeTensors格式的模型文件
 */
public class RealModelAnalyzer {
    /**
     * 程序主入口
     * @param args 命令行参数，第一个参数应该是模型文件路径
     */
    public static void main(String[] args) {
        // 检查命令行参数
        if (args.length == 0) {
            // 如果没有提供参数，打印使用说明
            System.err.println("请提供模型文件路径作为参数");
            System.err.println("用法: java RealModelAnalyzer <model_file_path>");
            return;
        }
        
        // 获取模型文件路径
        String modelPath = args[0];
        try {
            // 调用ModelAnalyzer类的静态方法分析模型
            ModelAnalyzer.analyzeRealModel(modelPath);
        } catch (Exception e) {
            // 捕获并打印分析过程中可能出现的异常
            System.err.println("分析模型时出错: " + e.getMessage());
            e.printStackTrace();
        }
    }
}