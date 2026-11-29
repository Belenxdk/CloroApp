package com.example.cloroapp

import android.content.SharedPreferences
import java.io.File
import org.mockito.ArgumentMatchers.anyBoolean
import org.mockito.ArgumentMatchers.anyString
import org.mockito.ArgumentMatchers.nullable
import org.mockito.Mockito.*

internal fun companyConfig() = sequenceOf(
    File("src/main/assets/company_config.json"),
    File("app/src/main/assets/company_config.json")
).first { it.isFile }.readText()

internal fun memoryPreferences(): SharedPreferences {
    val store = mutableMapOf<String, Any>()
    val pending = mutableMapOf<String, Any>()
    val preferences = mock(SharedPreferences::class.java)
    val editor = mock(SharedPreferences.Editor::class.java)
    `when`(preferences.edit()).thenReturn(editor)
    `when`(preferences.getString(anyString(), nullable(String::class.java))).thenAnswer {
        store[it.getArgument<String>(0)] as? String ?: it.getArgument<String?>(1)
    }
    `when`(preferences.getBoolean(anyString(), anyBoolean())).thenAnswer {
        store[it.getArgument<String>(0)] as? Boolean ?: it.getArgument<Boolean>(1)
    }
    `when`(editor.putString(anyString(), anyString())).thenAnswer {
        pending[it.getArgument(0)] = it.getArgument<String>(1)
        editor
    }
    `when`(editor.putBoolean(anyString(), anyBoolean())).thenAnswer {
        pending[it.getArgument(0)] = it.getArgument<Boolean>(1)
        editor
    }
    `when`(editor.commit()).thenAnswer {
        store.putAll(pending)
        pending.clear()
        true
    }
    doAnswer {
        editor.commit()
        null
    }.`when`(editor).apply()
    return preferences
}
