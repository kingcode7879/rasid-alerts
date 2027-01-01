package com.ali.rasidalerts;

import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;

/* loaded from: classes.dex */
final class VaultStore {
    static final String INDEX_FILE = "index.txt";
    private static final Object LOCK = new Object();
    static final String VAULT_DIR = "developer_vault";

    static final class Entry {
        final File file;
        final String mime;
        final long savedAt;
        final long size;

        Entry(File file, String str, long j, long j2) {
            this.file = file;
            this.mime = str;
            this.size = j;
            this.savedAt = j2;
        }
    }

    private VaultStore() {
    }

    static File vaultDir(File file) {
        if (file == null) {
            return null;
        }
        File file2 = new File(file, VAULT_DIR);
        if (!file2.exists() && !file2.mkdirs()) {
            return null;
        }
        return file2;
    }

    static int cleanupExpired(File file, long j) {
        synchronized (LOCK) {
            int i = 0;
            if (file != null) {
                if (new File(file, VAULT_DIR).exists()) {
                    File fileVaultDir = vaultDir(file);
                    if (fileVaultDir == null) {
                        return 0;
                    }
                    List<Entry> entriesLocked = readEntriesLocked(fileVaultDir, j);
                    ArrayList arrayList = new ArrayList();
                    for (Entry entry : entriesLocked) {
                        if (VaultLogic.isExpired(entry.savedAt, j)) {
                            if (!entry.file.exists() || entry.file.delete()) {
                                i++;
                            } else {
                                arrayList.add(entry);
                            }
                        } else {
                            arrayList.add(entry);
                        }
                    }
                    writeIndexLocked(fileVaultDir, arrayList);
                    return i;
                }
            }
            return 0;
        }
    }

    static List<Entry> loadActive(File file, long j) {
        synchronized (LOCK) {
            if (file != null) {
                if (new File(file, VAULT_DIR).exists()) {
                    File fileVaultDir = vaultDir(file);
                    if (fileVaultDir == null) {
                        return new ArrayList();
                    }
                    List<Entry> entriesLocked = readEntriesLocked(fileVaultDir, j);
                    ArrayList arrayList = new ArrayList();
                    ArrayList arrayList2 = new ArrayList();
                    for (Entry entry : entriesLocked) {
                        if (VaultLogic.isExpired(entry.savedAt, j)) {
                            if (entry.file.exists() && !entry.file.delete()) {
                                arrayList.add(entry);
                            }
                        } else {
                            arrayList.add(entry);
                            arrayList2.add(entry);
                        }
                    }
                    writeIndexLocked(fileVaultDir, arrayList);
                    Collections.sort(arrayList2, new Comparator<Entry>() { // from class: com.ali.rasidalerts.VaultStore.1
                        @Override // java.util.Comparator
                        public int compare(Entry entry2, Entry entry3) {
                            return Long.compare(entry3.savedAt, entry2.savedAt);
                        }
                    });
                    return arrayList2;
                }
            }
            return new ArrayList();
        }
    }

    static void appendIndex(File file, String str, String str2, long j, long j2) {
        synchronized (LOCK) {
            File vaultDir = vaultDir(file);
            if (vaultDir == null) {
                return;
            }
            FileOutputStream out = null;
            try {
                out = new FileOutputStream(new File(vaultDir, INDEX_FILE), true);
                out.write((str + "\t" + str2 + "\t" + j + "\t" + j2 + "\n").getBytes(StandardCharsets.UTF_8));
            } catch (IOException e) {
            } finally {
                closeQuietly(out);
            }
        }
    }

    static void removeFromIndex(File file, String str) {
        synchronized (LOCK) {
            File fileVaultDir = vaultDir(file);
            if (fileVaultDir == null) {
                return;
            }
            List<Entry> entriesLocked = readEntriesLocked(fileVaultDir, System.currentTimeMillis());
            ArrayList arrayList = new ArrayList();
            for (Entry entry : entriesLocked) {
                if (!entry.file.getName().equals(str)) {
                    arrayList.add(entry);
                }
            }
            writeIndexLocked(fileVaultDir, arrayList);
        }
    }

    private static List<Entry> readEntriesLocked(File file, long j) {
        long j2 = 0;
        HashMap map = new HashMap();
        File file2 = new File(file, INDEX_FILE);
        if (file2.exists()) {
            try {
                for (String str : new String(readAll(file2), StandardCharsets.UTF_8).split("\n")) {
                    String[] strArrSplit = str.split("\t", -1);
                    if (strArrSplit.length >= 1 && !strArrSplit[0].trim().isEmpty()) {
                        map.put(strArrSplit[0].trim(), strArrSplit);
                    }
                }
            } catch (IOException e) {
            }
        }
        ArrayList arrayList = new ArrayList();
        File[] fileArrListFiles = file.listFiles();
        if (fileArrListFiles == null) {
            return arrayList;
        }
        for (File file3 : fileArrListFiles) {
            if (file3.isFile() && !file3.getName().endsWith(".tmp") && !INDEX_FILE.equals(file3.getName())) {
                String[] strArr = (String[]) map.get(file3.getName());
                String strMimeForName = (strArr == null || strArr.length <= 1 || !VaultLogic.isImageMime(strArr[1])) ? mimeForName(file3.getName()) : strArr[1];
                j2 = 0;
                if (strArr != null && strArr.length > 3) {
                    try {
                        j2 = Long.parseLong(strArr[3].trim());
                    } catch (NumberFormatException e2) {
                    }
                }
                arrayList.add(new Entry(file3, strMimeForName, file3.length(), VaultLogic.effectiveSavedAt(j2, file3.lastModified(), j)));
            }
        }
        return arrayList;
    }

    private static void writeIndexLocked(File file, List<Entry> list) {
        FileOutputStream out = null;
        try {
            out = new FileOutputStream(new File(file, INDEX_FILE), false);
            StringBuilder sb = new StringBuilder();
            for (Entry entry : list) {
                sb.append(entry.file.getName()).append('\t').append(entry.mime).append('\t')
                        .append(entry.size).append('\t').append(entry.savedAt).append('\n');
            }
            out.write(sb.toString().getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
        } finally {
            closeQuietly(out);
        }
    }

    static String mimeForName(String str) {
        String lowerCase = str == null ? "" : str.toLowerCase(Locale.US);
        return (lowerCase.endsWith(".jpg") || lowerCase.endsWith(".jpeg")) ? "image/jpeg" : lowerCase.endsWith(".png") ? "image/png" : lowerCase.endsWith(".webp") ? "image/webp" : lowerCase.endsWith(".gif") ? "image/gif" : lowerCase.endsWith(".heic") ? "image/heic" : lowerCase.endsWith(".heif") ? "image/heif" : lowerCase.endsWith(".bmp") ? "image/bmp" : lowerCase.endsWith(".avif") ? "image/avif" : "image/jpeg";
    }

    private static byte[] readAll(File file) throws IOException {
        FileInputStream fileInputStream = new FileInputStream(file);
        try {
            ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
            byte[] bArr = new byte[8192];
            while (true) {
                int i = fileInputStream.read(bArr);
                if (i == -1) {
                    return byteArrayOutputStream.toByteArray();
                }
                byteArrayOutputStream.write(bArr, 0, i);
            }
        } finally {
            closeQuietly(fileInputStream);
        }
    }

    private static void closeQuietly(Closeable closeable) {
        if (closeable == null) {
            return;
        }
        try {
            closeable.close();
        } catch (IOException e) {
        }
    }
}
