package com.easytodo.easytodo.model

import java.time.LocalDateTime
import java.util.*

/**
 * 任务优先级枚举
 */
enum class Priority(val displayName: String, val order: Int) {
    HIGH("高", 1),
    MEDIUM("中", 2),
    LOW("低", 3);
    
    companion object {
        fun fromOrder(order: Int): Priority {
            return values().find { it.order == order } ?: MEDIUM
        }
    }
}

/**
 * TODO项数据模型
 */
data class TodoItem(
    val id: String = UUID.randomUUID().toString(),
    val content: String,
    val priority: Priority = Priority.MEDIUM,
    val completed: Boolean = false,
    val filePath: String? = null, // 文件路径（用于跳转）
    val lineNumber: Int = -1, // 行号（用于跳转）
    val todoType: String = "TODO", // TODO类型：TODO/BUG/FIXME/XXX
    val createdAt: LocalDateTime = LocalDateTime.now(),
    val updatedAt: LocalDateTime = LocalDateTime.now()
) {
    fun withContent(newContent: String): TodoItem {
        return copy(content = newContent, updatedAt = LocalDateTime.now())
    }

    fun toggleCompleted(): TodoItem {
        return copy(completed = !completed, updatedAt = LocalDateTime.now())
    }
    
    fun withPriority(newPriority: Priority): TodoItem {
        return copy(priority = newPriority, updatedAt = LocalDateTime.now())
    }
}

