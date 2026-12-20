package io.github.sleeplessindex.tomato.shizuku;

import android.os.ParcelFileDescriptor;
import io.github.sleeplessindex.tomato.shizuku.RemoteEntry;

interface IFileService {
    void destroy() = 16777114;

    List<RemoteEntry> list(String path) = 1;
    boolean exists(String path) = 2;
    boolean isDirectory(String path) = 3;
    boolean mkdir(String path) = 4;
    boolean delete(String path) = 5;
    boolean rename(String from, String to) = 6;
    ParcelFileDescriptor openRead(String path) = 7;
    ParcelFileDescriptor openWrite(String path) = 8;
}
