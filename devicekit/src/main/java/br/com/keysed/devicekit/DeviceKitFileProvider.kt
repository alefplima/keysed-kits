package br.com.keysed.devicekit

import androidx.core.content.FileProvider

/** FileProvider próprio da DeviceKit: não colide com outro FileProvider do app. */
class DeviceKitFileProvider : FileProvider()
