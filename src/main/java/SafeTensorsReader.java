import java.io.*;
import java.nio.*;
import java.nio.channels.*;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Collectors;

/**
 * SafeTensors文件读取器
 * 用于读取HuggingFace的SafeTensors格式模型文件
 * SafeTensors是一种新型的序列化格式，旨在替代pickle格式，具有以下优势：
 * 1. 安全性：不执行任意代码
 * 2. 速度快：使用零拷贝技术
 * 3. 结构化：具有明确的文件结构
 */
public class SafeTensorsReader {
    
    /**
     * 读取SafeTensors文件头部信息
     * SafeTensors文件结构：
     * - 前8字节：头部长度（little-endian编码的uint64）
     * - 接下来的部分：JSON格式的头部信息
     * - 剩余部分：模型参数数据
     * @param filePath SafeTensors文件路径
     * @return 包含头部信息的Map对象
     * @throws Exception 文件读取过程中可能出现的异常
     */
    public static Map<String, Object> readHeader(String filePath) throws Exception {
        try (RandomAccessFile file = new RandomAccessFile(filePath, "r");
             FileChannel channel = file.getChannel()) {
            
            // 读取头部长度（前8字节）
            ByteBuffer lengthBuffer = ByteBuffer.allocate(8);
            channel.read(lengthBuffer);
            lengthBuffer.flip();
            
            // 使用小端序读取long值
            long headerLength = lengthBuffer.order(ByteOrder.LITTLE_ENDIAN).getLong();
            
            // 读取头部数据
            ByteBuffer headerBuffer = ByteBuffer.allocate((int) headerLength);
            channel.read(headerBuffer);
            headerBuffer.flip();
            
            // 将头部数据转换为字符串
            byte[] headerBytes = new byte[headerBuffer.remaining()];
            headerBuffer.get(headerBytes);
            String headerJson = new String(headerBytes);
            
            System.out.println("头部信息: " + headerJson);
            
            // 创建返回结果Map
            Map<String, Object> headerInfo = new HashMap<>();
            headerInfo.put("headerLength", headerLength);
            headerInfo.put("headerJson", headerJson);
            
            return headerInfo;
        }
    }
    
    /**
     * 读取模型参数
     * 从SafeTensors文件中读取模型参数数据
     * 使用随机采样策略，从整个文件中随机选择参数以获得更具代表性的样本
     * @param filePath SafeTensors文件路径
     * @return 参数列表
     * @throws Exception 文件读取过程中可能出现的异常
     */
    public static List<Double> readParameters(String filePath) throws Exception {
        // 首先获取参数数据的总大小和位置
        long headerLength;
        long paramDataStartPos;
        long paramDataSize;
        
        try (RandomAccessFile file = new RandomAccessFile(filePath, "r");
             FileChannel channel = file.getChannel()) {
            
            // 读取头部长度（前8字节）
            ByteBuffer lengthBuffer = ByteBuffer.allocate(8);
            channel.read(lengthBuffer);
            lengthBuffer.flip();
            // 使用小端序读取long值
            headerLength = lengthBuffer.order(ByteOrder.LITTLE_ENDIAN).getLong();
            
            // 计算参数数据开始位置和大小
            paramDataStartPos = 8 + headerLength;
            paramDataSize = channel.size() - paramDataStartPos;
            System.out.println("参数数据大小: " + paramDataSize + " 字节");
        }
        
        // 计算总共可读取的参数数量（每个参数4字节）
        int totalParams = (int) (paramDataSize / 4);
        int targetSampleSize = Math.min(1000000, totalParams); // 限制采样数量
        
        // 生成随机采样位置
        Random random = new Random();
        Set<Integer> selectedIndices = new HashSet<>();
        while (selectedIndices.size() < targetSampleSize) {
            selectedIndices.add(random.nextInt(totalParams));
        }
        
        // 将选中的索引排序以优化读取性能
        List<Integer> sortedIndices = new ArrayList<>(selectedIndices);
        Collections.sort(sortedIndices);
        
        // 从文件中读取选中的参数
        List<Double> parameters = new ArrayList<>();
        try (RandomAccessFile file = new RandomAccessFile(filePath, "r");
             FileChannel channel = file.getChannel()) {
            
            for (int index : sortedIndices) {
                // 计算参数在文件中的位置
                long paramPos = paramDataStartPos + (long) index * 4;
                
                // 移动到参数位置
                channel.position(paramPos);

                // 读取4字节参数数据
                ByteBuffer paramBuffer = ByteBuffer.allocate(4);
                channel.read(paramBuffer);
                paramBuffer.flip();
                paramBuffer.order(ByteOrder.LITTLE_ENDIAN);

                float param = paramBuffer.getFloat();
                parameters.add((double) param);

                // 每读取50万参数打印一次进度
                if (parameters.size() % 500000 == 0) {
                    System.out.println("已读取 " + parameters.size() + " 个参数");
                }
            }
        }
        
        System.out.println("总共读取了 " + parameters.size() + " 个参数");
        return parameters;
    }
}