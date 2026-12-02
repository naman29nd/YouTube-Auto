package com.example.youtubeauto;

import android.os.ParcelFileDescriptor;

interface IUserService {
    String installApkFromFd(in ParcelFileDescriptor apkFd, long sizeBytes, String installerPackage);
    void destroy();
}
