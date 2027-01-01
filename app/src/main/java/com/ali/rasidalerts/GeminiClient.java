package com.ali.rasidalerts;

import com.ali.rasidalerts.AiSellerMessage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/* loaded from: classes.dex */
public final class GeminiClient {
    private static final int CONNECT_TIMEOUT_MS = 5000;
    private static final int MAX_RESPONSE_BYTES = 65536;
    private static final int READ_TIMEOUT_MS = 12000;

    private GeminiClient() {
    }

    public static String analyzeToMessage(String str, String str2, String str3, int i) {
        return analyzeToMessage(str, str2, str3, i, null, null);
    }

    public static String analyzeToMessage(String str, String str2, String str3, int i, String str4, String str5) {
        AiSellerMessage.Facts response;
        try {
            String strPost = post(AiSellerMessage.ENDPOINT, str, AiSellerMessage.buildRequestJson(str2, str3, i, str4, str5));
            if (strPost == null || (response = AiSellerMessage.parseResponse(strPost)) == null) {
                return null;
            }
            return AiSellerMessage.buildMessage(response, str2, str3, i);
        } catch (Exception e) {
            return null;
        }
    }

    public static boolean testConnection(String str) {
        HttpURLConnection connection = null;
        try {
            connection = open(AiSellerMessage.MODEL_ENDPOINT, str);
            connection.setRequestMethod("GET");
            int responseCode = connection.getResponseCode();
            drainQuietly(connection);
            return responseCode >= 200 && responseCode < 300;
        } catch (Exception e) {
            return false;
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private static String post(String str, String str2, String str3) {
        HttpURLConnection connection = null;
        try {
            connection = open(str, str2);
            connection.setRequestMethod("POST");
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            byte[] bytes = str3.getBytes(StandardCharsets.UTF_8);
            connection.setFixedLengthStreamingMode(bytes.length);
            OutputStream outputStream = connection.getOutputStream();
            outputStream.write(bytes);
            outputStream.flush();
            outputStream.close();
            int responseCode = connection.getResponseCode();
            if (responseCode >= 200 && responseCode < 300) {
                return readCapped(connection.getInputStream());
            }
            drainQuietly(connection);
            return null;
        } catch (Exception e) {
            return null;
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private static HttpURLConnection open(String str, String str2) throws Exception {
        URL url = new URL(str);
        if (!"https".equals(url.getProtocol()) || !"generativelanguage.googleapis.com".equals(url.getHost())) {
            throw new IllegalStateException("endpoint غير مسموح");
        }
        HttpURLConnection httpURLConnection = (HttpURLConnection) url.openConnection();
        httpURLConnection.setConnectTimeout(CONNECT_TIMEOUT_MS);
        httpURLConnection.setReadTimeout(READ_TIMEOUT_MS);
        httpURLConnection.setInstanceFollowRedirects(false);
        httpURLConnection.setRequestProperty("x-goog-api-key", str2);
        httpURLConnection.setRequestProperty("Accept", "application/json");
        return httpURLConnection;
    }

    private static String readCapped(InputStream inputStream) throws Exception {
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
        byte[] bArr = new byte[4096];
        int i = 0;
        while (true) {
            int i2 = inputStream.read(bArr);
            if (i2 != -1) {
                i += i2;
                if (i > MAX_RESPONSE_BYTES) {
                    return null;
                }
                byteArrayOutputStream.write(bArr, 0, i2);
            } else {
                inputStream.close();
                return new String(byteArrayOutputStream.toByteArray(), StandardCharsets.UTF_8);
            }
        }
    }

    private static void drainQuietly(HttpURLConnection httpURLConnection) throws IOException {
        try {
            InputStream errorStream = httpURLConnection.getErrorStream();
            if (errorStream != null) {
                byte[] bArr = new byte[1024];
                int i = 0;
                while (true) {
                    int i2 = errorStream.read(bArr);
                    if (i2 == -1 || i >= 8192) {
                        break;
                    } else {
                        i += i2;
                    }
                }
                errorStream.close();
            }
        } catch (Exception e) {
        }
    }
}
