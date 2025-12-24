package com.easytodo.easytodo.storage

import com.easytodo.easytodo.model.Priority
import com.easytodo.easytodo.model.TodoItem
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.*
import com.intellij.util.xmlb.XmlSerializerUtil
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * TODO存储管理
 * 支持全局和项目级别的存储
 */
@State(
    name = "EasyTodoStorage",
    storages = [Storage(value = "easytodo.xml", roamingType = RoamingType.DISABLED)]
)
@Service(Service.Level.APP)
class GlobalTodoStorage : PersistentStateComponent<GlobalTodoStorage.State> {
    data class State(
        var todos: MutableList<TodoItemData> = mutableListOf()
    )

    data class TodoItemData(
        var id: String = "",
        var content: String = "",
        var priority: Int = Priority.MEDIUM.order,
        var completed: Boolean = false,
        var filePath: String? = null,
        var lineNumber: Int = -1,
        var todoType: String = "TODO",
        var createdAt: String = "",
        var updatedAt: String = ""
    ) {
        fun toTodoItem(): TodoItem {
            val formatter = DateTimeFormatter.ISO_LOCAL_DATE_TIME
            return TodoItem(
                id = id,
                content = content,
                priority = Priority.fromOrder(priority),
                completed = completed,
                filePath = filePath,
                lineNumber = lineNumber,
                todoType = todoType,
                createdAt = if (createdAt.isNotEmpty()) LocalDateTime.parse(createdAt, formatter) else LocalDateTime.now(),
                updatedAt = if (updatedAt.isNotEmpty()) LocalDateTime.parse(updatedAt, formatter) else LocalDateTime.now()
            )
        }

        companion object {
            fun fromTodoItem(item: TodoItem): TodoItemData {
                val formatter = DateTimeFormatter.ISO_LOCAL_DATE_TIME
                return TodoItemData(
                    id = item.id,
                    content = item.content,
                    priority = item.priority.order,
                    completed = item.completed,
                    filePath = item.filePath,
                    lineNumber = item.lineNumber,
                    todoType = item.todoType,
                    createdAt = item.createdAt.format(formatter),
                    updatedAt = item.updatedAt.format(formatter)
                )
            }
        }
    }

    private var state = State()

    override fun getState(): State = state

    override fun loadState(state: State) {
        XmlSerializerUtil.copyBean(state, this.state)
    }

    fun getAllTodos(): List<TodoItem> {
        return state.todos.map { it.toTodoItem() }
    }

    fun addTodo(todo: TodoItem) {
        state.todos.add(TodoItemData.fromTodoItem(todo))
    }

    fun updateTodo(todo: TodoItem) {
        val index = state.todos.indexOfFirst { it.id == todo.id }
        if (index >= 0) {
            state.todos[index] = TodoItemData.fromTodoItem(todo)
        }
    }

    fun deleteTodo(id: String) {
        state.todos.removeAll { it.id == id }
    }

    fun clearCompleted() {
        state.todos.removeAll { it.completed }
    }
    
    companion object {
        @JvmStatic
        fun getInstance(): GlobalTodoStorage {
            return ApplicationManager.getApplication().getService(GlobalTodoStorage::class.java)
        }
    }
}

/**
 * 项目级别的TODO存储
 */
@State(
    name = "EasyTodoProjectStorage",
    storages = [Storage(value = "easytodo-project.xml")]
)
@Service(Service.Level.PROJECT)
class ProjectTodoStorage : PersistentStateComponent<ProjectTodoStorage.State> {
    data class State(
        var todos: MutableList<TodoItemData> = mutableListOf()
    )

    data class TodoItemData(
        var id: String = "",
        var content: String = "",
        var priority: Int = Priority.MEDIUM.order,
        var completed: Boolean = false,
        var filePath: String? = null,
        var lineNumber: Int = -1,
        var todoType: String = "TODO",
        var createdAt: String = "",
        var updatedAt: String = ""
    ) {
        fun toTodoItem(): TodoItem {
            val formatter = DateTimeFormatter.ISO_LOCAL_DATE_TIME
            return TodoItem(
                id = id,
                content = content,
                priority = Priority.fromOrder(priority),
                completed = completed,
                filePath = filePath,
                lineNumber = lineNumber,
                todoType = todoType,
                createdAt = if (createdAt.isNotEmpty()) LocalDateTime.parse(createdAt, formatter) else LocalDateTime.now(),
                updatedAt = if (updatedAt.isNotEmpty()) LocalDateTime.parse(updatedAt, formatter) else LocalDateTime.now()
            )
        }

        companion object {
            fun fromTodoItem(item: TodoItem): TodoItemData {
                val formatter = DateTimeFormatter.ISO_LOCAL_DATE_TIME
                return TodoItemData(
                    id = item.id,
                    content = item.content,
                    priority = item.priority.order,
                    completed = item.completed,
                    filePath = item.filePath,
                    lineNumber = item.lineNumber,
                    todoType = item.todoType,
                    createdAt = item.createdAt.format(formatter),
                    updatedAt = item.updatedAt.format(formatter)
                )
            }
        }
    }

    private var state = State()

    override fun getState(): State = state

    override fun loadState(state: State) {
        XmlSerializerUtil.copyBean(state, this.state)
    }

    fun getAllTodos(): List<TodoItem> {
        return state.todos.map { it.toTodoItem() }
    }

    fun addTodo(todo: TodoItem) {
        state.todos.add(TodoItemData.fromTodoItem(todo))
    }

    fun updateTodo(todo: TodoItem) {
        val index = state.todos.indexOfFirst { it.id == todo.id }
        if (index >= 0) {
            state.todos[index] = TodoItemData.fromTodoItem(todo)
        }
    }

    fun deleteTodo(id: String) {
        state.todos.removeAll { it.id == id }
    }

    fun clearCompleted() {
        state.todos.removeAll { it.completed }
    }
}

