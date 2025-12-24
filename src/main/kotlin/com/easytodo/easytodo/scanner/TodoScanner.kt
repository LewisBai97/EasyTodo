package com.easytodo.easytodo.scanner

import com.easytodo.easytodo.model.Priority
import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.project.Project
import com.intellij.openapi.roots.ProjectRootManager
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiComment
import com.intellij.psi.PsiManager
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.util.PsiTreeUtil
import java.util.regex.Pattern

/**
 * TODO扫描器
 * 扫描项目中的TODO注释
 */
class TodoScanner(private val project: Project) {
    
    data class ScannedTodo(
        val content: String,
        val filePath: String,
        val lineNumber: Int,
        val priority: Priority,
        val todoType: String // TODO类型：TODO/BUG/FIXME/XXX/NOTE/HACK
    )
    
    /**
     * 扫描项目中的所有TODO注释
     */
    fun scanTodos(): List<ScannedTodo> {
        val todos = mutableListOf<ScannedTodo>()
        val projectRootManager = ProjectRootManager.getInstance(project)
        val searchScope = GlobalSearchScope.projectScope(project)
        
        // 获取所有源代码文件
        val sourceRoots = projectRootManager.contentSourceRoots
        
        sourceRoots.forEach { root ->
            scanDirectory(root, todos)
        }
        
        return todos
    }
    
    private fun scanDirectory(directory: VirtualFile, todos: MutableList<ScannedTodo>) {
        try {
            directory.children.forEach { file ->
                if (file.isDirectory) {
                    // 跳过隐藏目录和构建目录
                    if (!file.name.startsWith(".") && 
                        !file.name.equals("build", ignoreCase = true) &&
                        !file.name.equals("target", ignoreCase = true) &&
                        !file.name.equals("out", ignoreCase = true)) {
                        scanDirectory(file, todos)
                    }
                } else {
                    // 只扫描源代码文件
                    if (isSourceFile(file)) {
                        scanFile(file, todos)
                    }
                }
            }
        } catch (e: Exception) {
            // 忽略无法访问的文件
        }
    }
    
    private fun isSourceFile(file: VirtualFile): Boolean {
        val name = file.name.lowercase()
        return name.endsWith(".java") ||
                name.endsWith(".kt") ||
                name.endsWith(".js") ||
                name.endsWith(".ts") ||
                name.endsWith(".jsx") ||
                name.endsWith(".tsx") ||
                name.endsWith(".py") ||
                name.endsWith(".go") ||
                name.endsWith(".rs") ||
                name.endsWith(".cpp") ||
                name.endsWith(".c") ||
                name.endsWith(".h") ||
                name.endsWith(".cs") ||
                name.endsWith(".swift") ||
                name.endsWith(".php") ||
                name.endsWith(".rb") ||
                name.endsWith(".scala") ||
                name.endsWith(".clj") ||
                name.endsWith(".groovy")
    }
    
    private fun scanFile(file: VirtualFile, todos: MutableList<ScannedTodo>) {
        try {
            // 使用ReadAction包装PSI访问
            val result = ReadAction.compute<List<ScannedTodo>, RuntimeException> {
                val psiFile = PsiManager.getInstance(project).findFile(file) ?: return@compute emptyList()
                val document = psiFile.viewProvider.document ?: return@compute emptyList()
                val fileTodos = mutableListOf<ScannedTodo>()
                
                // 使用PSI树遍历查找注释
                PsiTreeUtil.processElements(psiFile) { element ->
                    if (element is PsiComment) {
                        val commentText = element.text
                        // 匹配多种TODO格式：TODO xxx, // TODO xxx, /* TODO xxx */, # TODO xxx
                        // 要求：关键字后只允许三种情况：1.无内容 2.空格 3.冒号
                        // 关键字前不能是字母、数字或中文字符（避免匹配到"调整xxx乡"中的"xxx"）
                        // 关键字后不能直接跟其他字符（包括中文），必须是空格、冒号或字符串结束
                        // 忽略大小写，支持 TODO/BUG/FIXME/XXX/HACK
                        val todoPattern = Pattern.compile(
                            "(?i)(?<![a-zA-Z0-9\\u4e00-\\u9fa5])(TODO|BUG|FIXME|XXX|HACK)(?=\\s|:|$)(?:(\\s|:)(.*?))?(?://|/\\*|\\*/|\\*|$)",
                            Pattern.CASE_INSENSITIVE or Pattern.DOTALL
                        )
                        val matcher = todoPattern.matcher(commentText)
                        
                        if (matcher.find()) {
                            val todoType = matcher.group(1)?.uppercase() ?: "TODO"
                            
                            // group(2) 是空格或冒号，group(3) 是内容
                            // group(2) 是空格或冒号，group(3) 是内容（如果有）
                            var todoContent = matcher.group(3)?.trim() ?: ""
                            
                            // 清理注释符号
                            todoContent = todoContent
                                .replace(Regex("^[/\\*#\\s:]+"), "")
                                .replace(Regex("[\\*/\\s]+$"), "")
                                .trim()
                            
                            // 如果内容为空，使用默认内容
                            if (todoContent.isEmpty()) {
                                todoContent = "$todoType 注释"
                            }
                            
                            val priority = determinePriority(todoType, todoContent)
                            val lineNumber = document.getLineNumber(element.textOffset)
                            
                            fileTodos.add(
                                ScannedTodo(
                                    content = todoContent,
                                    filePath = file.path,
                                    lineNumber = lineNumber + 1, // 转换为1-based行号
                                    priority = priority,
                                    todoType = todoType
                                )
                            )
                        }
                    }
                    true
                }
                fileTodos
            }
            
            todos.addAll(result)
        } catch (e: Exception) {
            // 忽略无法解析的文件
        }
    }
    
    /**
     * 根据TODO类型和内容确定优先级
     */
    private fun determinePriority(todoType: String, content: String): Priority {
        val upperContent = content.uppercase()
        
        // 如果内容中包含优先级关键词
        if (upperContent.contains("HIGH") || upperContent.contains("高") || 
            upperContent.contains("URGENT") || upperContent.contains("紧急")) {
            return Priority.HIGH
        }
        if (upperContent.contains("LOW") || upperContent.contains("低") || 
            upperContent.contains("MINOR") || upperContent.contains("次要")) {
            return Priority.LOW
        }
        
        // 根据TODO类型确定优先级
        return when (todoType) {
            "BUG", "FIXME" -> Priority.HIGH
            "HACK", "XXX" -> Priority.MEDIUM
            "NOTE" -> Priority.LOW
            else -> Priority.MEDIUM
        }
    }
}

