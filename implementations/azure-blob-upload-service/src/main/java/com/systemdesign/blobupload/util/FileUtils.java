package com.systemdesign.blobupload.util;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;

/**
 * Utility class for file-related operations
 */
public final class FileUtils {

    private FileUtils() {
        // Utility class
    }

    /**
     * Calculate MD5 hash of data
     *
     * @param data Byte array to hash
     * @return Base64 encoded MD5 hash
     */
    public static String calculateMD5(byte[] data) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] digest = md.digest(data);
            return Base64.getEncoder().encodeToString(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("MD5 algorithm not available", e);
        }
    }

    /**
     * Calculate SHA-256 hash of data
     *
     * @param data Byte array to hash
     * @return Hex encoded SHA-256 hash
     */
    public static String calculateSHA256(byte[] data) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(data);
            return bytesToHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 algorithm not available", e);
        }
    }

    /**
     * Convert bytes to hexadecimal string
     *
     * @param bytes Byte array
     * @return Hex string
     */
    private static String bytesToHex(byte[] bytes) {
        StringBuilder hexString = new StringBuilder();
        for (byte b : bytes) {
            String hex = Integer.toHexString(0xff & b);
            if (hex.length() == 1) {
                hexString.append('0');
            }
            hexString.append(hex);
        }
        return hexString.toString();
    }

    /**
     * Format file size in human-readable format
     *
     * @param bytes Size in bytes
     * @return Human-readable size string
     */
    public static String formatFileSize(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        } else if (bytes < 1024 * 1024) {
            return String.format("%.2f KB", bytes / 1024.0);
        } else if (bytes < 1024 * 1024 * 1024) {
            return String.format("%.2f MB", bytes / (1024.0 * 1024));
        } else {
            return String.format("%.2f GB", bytes / (1024.0 * 1024 * 1024));
        }
    }

    /**
     * Get MIME type from file extension
     *
     * @param filename Filename with extension
     * @return MIME type string
     */
    public static String getMimeType(String filename) {
        if (filename == null) {
            return "application/octet-stream";
        }
        
        String extension = filename.substring(filename.lastIndexOf('.') + 1).toLowerCase();
        
        return switch (extension) {
            case "json" -> "application/json";
            case "csv" -> "text/csv";
            case "txt", "log" -> "text/plain";
            case "xml" -> "application/xml";
            case "pdf" -> "application/pdf";
            case "zip" -> "application/zip";
            case "gz", "gzip" -> "application/gzip";
            case "html", "htm" -> "text/html";
            default -> "application/octet-stream";
        };
    }

    /**
     * Validate file size is within limits
     *
     * @param sizeInBytes File size in bytes
     * @param maxSizeInMB Maximum allowed size in MB
     * @return true if within limit
     */
    public static boolean isWithinSizeLimit(long sizeInBytes, int maxSizeInMB) {
        return sizeInBytes <= (long) maxSizeInMB * 1024 * 1024;
    }
}

