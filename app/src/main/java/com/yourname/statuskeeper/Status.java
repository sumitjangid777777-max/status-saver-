package com.yourname.statuskeeper;

import android.net.Uri;

final class Status {
    final Uri uri;
    final String name;
    final String mime;
    final long modified;

    Status(Uri uri, String name, String mime, long modified) {
        this.uri = uri;
        this.name = name;
        this.mime = mime;
        this.modified = modified;
    }

    boolean isVideo() { return mime.startsWith("video/"); }
}
