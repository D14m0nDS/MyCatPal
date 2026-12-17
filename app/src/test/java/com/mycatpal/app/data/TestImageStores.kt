package com.mycatpal.app.data

import java.io.File

/** For tests that never store an image: points to a folder that is never created. */
fun unusedImageStore() = ImageStore(File(System.getProperty("java.io.tmpdir"), "mycatpal-test-no-images"))
