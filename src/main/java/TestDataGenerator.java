import java.io.RandomAccessFile;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.util.Random;

/**
 * Generate test SafeTensors file
 * Used to verify the model analyzer functionality
 */
public class TestDataGenerator {
    public static void main(String[] args) throws Exception {
        if (args.length < 1) {
            System.out.println("Usage: java TestDataGenerator <output_file_path>");
            return;
        }
        
        String outputPath = args[0];
        int numParams = 10000; // Generate 10k parameters for testing
        
        // Generate simulated model parameters (normal distribution)
        float[] params = new float[numParams];
        Random random = new Random();
        for (int i = 0; i < numParams; i++) {
            // Use normal distribution to generate parameters, mean 0, std dev 0.1
            params[i] = (float) (random.nextGaussian() * 0.1);
        }
        
        // Create JSON header
        String headerJson = "{";
        headerJson += "\"param1\":{\"dtype\":\"F32\",\"shape\":[" + numParams + "],\"data_offsets\":[0," + (numParams * 4) + "]}";
        headerJson += "}";
        
        // Write SafeTensors file
        try (FileOutputStream fos = new FileOutputStream(outputPath);
             FileChannel channel = fos.getChannel()) {
            
            // Write header length (8 bytes, little endian)
            byte[] headerBytes = headerJson.getBytes("UTF-8");
            ByteBuffer lengthBuffer = ByteBuffer.allocate(8);
            lengthBuffer.order(ByteOrder.LITTLE_ENDIAN);
            lengthBuffer.putLong(headerBytes.length);
            lengthBuffer.flip();
            channel.write(lengthBuffer);
            
            // Write header JSON
            channel.write(ByteBuffer.wrap(headerBytes));
            
            // Write parameter data (little endian)
            ByteBuffer dataBuffer = ByteBuffer.allocate(numParams * 4);
            dataBuffer.order(ByteOrder.LITTLE_ENDIAN);
            for (float param : params) {
                dataBuffer.putFloat(param);
            }
            dataBuffer.flip();
            channel.write(dataBuffer);
        }
        
        System.out.println("Test file generated: " + outputPath);
        System.out.println("Parameter count: " + numParams);
        System.out.println("Parameter range: [" + getMin(params) + ", " + getMax(params) + "]");
    }
    
    private static float getMin(float[] arr) {
        float min = arr[0];
        for (float val : arr) {
            if (val < min) min = val;
        }
        return min;
    }
    
    private static float getMax(float[] arr) {
        float max = arr[0];
        for (float val : arr) {
            if (val > max) max = val;
        }
        return max;
    }
}