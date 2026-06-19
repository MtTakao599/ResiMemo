package com.mttakao.resimemo.util

import java.time.LocalDate
import java.time.format.DateTimeFormatter

object BackupFileHelper {
    fun defaultBackupFileName(date: LocalDate = LocalDate.now()): String {
        val formatted = date.format(DateTimeFormatter.ISO_LOCAL_DATE)
        return "resimemo_backup_$formatted.json"
    }

    fun defaultFullBackupFileName(date: LocalDate = LocalDate.now()): String {
        val formatted = date.format(DateTimeFormatter.ISO_LOCAL_DATE)
        return "resimemo_full_backup_$formatted.zip"
    }
}
