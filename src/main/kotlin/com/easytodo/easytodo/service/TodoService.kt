package com.easytodo.easytodo.service

import com.easytodo.easytodo.model.Priority
import com.easytodo.easytodo.model.TodoItem
import com.easytodo.easytodo.storage.GlobalTodoStorage
import com.easytodo.easytodo.storage.ProjectTodoStorage
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.Service
import com.intellij.openapi.project.Project

/**
 * TODO服务接口
 */
interface TodoService {
    fun getAllTodos(): List<TodoItem>
    fun addTodo(content: String, priority: Priority = Priority.MEDIUM, todoType: String = "TODO"): TodoItem
    fun addTodo(todo: TodoItem): TodoItem
    fun updateTodo(todo: TodoItem)
    fun deleteTodo(id: String)
    fun toggleTodo(id: String)
    fun clearCompleted()
}

/**
 * 全局TODO服务
 */
@Service(Service.Level.APP)
class GlobalTodoService : TodoService {
    private val storage: GlobalTodoStorage
        get() = ApplicationManager.getApplication().getService(GlobalTodoStorage::class.java)
    
    companion object {
        @JvmStatic
        fun getInstance(): GlobalTodoService {
            return ApplicationManager.getApplication().getService(GlobalTodoService::class.java)
        }
    }

    override fun getAllTodos(): List<TodoItem> {
        // 按优先级从高到低排序，未完成的优先显示
        return storage.getAllTodos().sortedWith(
            compareBy<TodoItem> { it.completed }
                .thenBy { it.priority.order }
        )
    }

    override fun addTodo(content: String, priority: Priority, todoType: String): TodoItem {
        val todo = TodoItem(content = content, priority = priority, todoType = todoType)
        storage.addTodo(todo)
        return todo
    }
    
    override fun addTodo(todo: TodoItem): TodoItem {
        storage.addTodo(todo)
        return todo
    }

    override fun updateTodo(todo: TodoItem) {
        storage.updateTodo(todo)
    }

    override fun deleteTodo(id: String) {
        storage.deleteTodo(id)
    }

    override fun toggleTodo(id: String) {
        val todos = storage.getAllTodos()
        val todo = todos.find { it.id == id } ?: return
        storage.updateTodo(todo.toggleCompleted())
    }

    override fun clearCompleted() {
        storage.clearCompleted()
    }
}

/**
 * 项目TODO服务
 */
class ProjectTodoService(private val project: Project) : TodoService {
    private val storage: ProjectTodoStorage
        get() = project.getService(ProjectTodoStorage::class.java)

    override fun getAllTodos(): List<TodoItem> {
        // 按优先级从高到低排序，未完成的优先显示
        return storage.getAllTodos().sortedWith(
            compareBy<TodoItem> { it.completed }
                .thenBy { it.priority.order }
        )
    }

    override fun addTodo(content: String, priority: Priority, todoType: String): TodoItem {
        val todo = TodoItem(content = content, priority = priority, todoType = todoType)
        storage.addTodo(todo)
        return todo
    }
    
    override fun addTodo(todo: TodoItem): TodoItem {
        storage.addTodo(todo)
        return todo
    }

    override fun updateTodo(todo: TodoItem) {
        storage.updateTodo(todo)
    }

    override fun deleteTodo(id: String) {
        storage.deleteTodo(id)
    }

    override fun toggleTodo(id: String) {
        val todos = storage.getAllTodos()
        val todo = todos.find { it.id == id } ?: return
        storage.updateTodo(todo.toggleCompleted())
    }

    override fun clearCompleted() {
        storage.clearCompleted()
    }
}

