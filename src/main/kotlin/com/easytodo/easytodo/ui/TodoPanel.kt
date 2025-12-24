package com.easytodo.easytodo.ui

import com.easytodo.easytodo.model.Priority
import com.easytodo.easytodo.model.TodoItem
import com.easytodo.easytodo.scanner.TodoScanner
import com.easytodo.easytodo.service.GlobalTodoService
import com.easytodo.easytodo.service.ProjectTodoService
import com.easytodo.easytodo.service.TodoService
import com.intellij.icons.AllIcons
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.fileTypes.FileTypeManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.LocalFileSystem
import javax.swing.Icon
import com.intellij.ui.CheckboxTree
import com.intellij.ui.CheckedTreeNode
import com.intellij.ui.JBColor
import com.intellij.ui.components.JBScrollPane
import com.intellij.util.ui.JBUI
import com.intellij.util.ui.UIUtil
import java.awt.BorderLayout
import java.awt.Dimension
import java.awt.FlowLayout
import java.awt.event.KeyAdapter
import java.awt.event.KeyEvent
import javax.swing.*
import javax.swing.tree.DefaultTreeModel
import javax.swing.tree.TreePath

/**
 * TODO主面板
 */
class TodoPanel(private val project: Project) : JPanel(BorderLayout()) {
    private var currentMode: TodoMode = TodoMode.GLOBAL
    private var currentService: TodoService = GlobalTodoService.getInstance()
    
    private val modeComboBox = JComboBox<TodoMode>(TodoMode.values())
    private val priorityComboBox = JComboBox<Priority>(Priority.values())
    private val typeComboBox = JComboBox<String>(arrayOf("TODO", "BUG", "FIXME", "XXX"))
    private val inputField = JTextField()
    private val addButton = JButton("添加")
    private val scanButton = JButton("扫描TODO")
    private val clearButton = JButton("清除已完成")
    private val todoListPanel = JPanel()
    
    enum class TodoMode(val displayName: String) {
        GLOBAL("全局"),
        PROJECT("项目")
    }

    init {
        setupUI()
        setupListeners()
        refreshTodos()
    }

    private fun setupUI() {
        // 设置模式选择器的显示
        modeComboBox.renderer = object : DefaultListCellRenderer() {
            override fun getListCellRendererComponent(
                list: JList<*>?,
                value: Any?,
                index: Int,
                isSelected: Boolean,
                cellHasFocus: Boolean
            ): java.awt.Component {
                val component = super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus)
                if (value is TodoMode) {
                    (component as JLabel).text = value.displayName
                }
                return component
            }
        }
        
        // 设置优先级选择器的显示
        priorityComboBox.renderer = object : DefaultListCellRenderer() {
            override fun getListCellRendererComponent(
                list: JList<*>?,
                value: Any?,
                index: Int,
                isSelected: Boolean,
                cellHasFocus: Boolean
            ): java.awt.Component {
                val component = super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus)
                if (value is Priority) {
                    (component as JLabel).text = value.displayName
                }
                return component
            }
        }
        priorityComboBox.selectedItem = Priority.MEDIUM
        
        // 顶部工具栏 - 使用垂直布局以适应右侧面板
        val toolbar = JPanel()
        toolbar.layout = BoxLayout(toolbar, BoxLayout.Y_AXIS)
        toolbar.background = UIUtil.getPanelBackground()
        
        // 第一行：模式、类型和优先级
        val row1 = JPanel(FlowLayout(FlowLayout.LEFT, 5, 5))
        row1.background = UIUtil.getPanelBackground()
        row1.add(JLabel("模式:"))
        row1.add(modeComboBox)
        row1.add(Box.createHorizontalStrut(10))
        row1.add(JLabel("类型:"))
        row1.add(typeComboBox)
        row1.add(Box.createHorizontalStrut(10))
        row1.add(JLabel("优先级:"))
        row1.add(priorityComboBox)
        
        // 第二行：输入框和添加按钮
        val row2 = JPanel(BorderLayout(5, 5))
        row2.background = UIUtil.getPanelBackground()
        // 设置输入框最大字符数为100，允许粘贴（但会截断到100字符）
        val document = inputField.document as javax.swing.text.PlainDocument
        document.documentFilter = object : javax.swing.text.DocumentFilter() {
            override fun replace(
                fb: javax.swing.text.DocumentFilter.FilterBypass,
                offset: Int,
                length: Int,
                text: String?,
                attrs: javax.swing.text.AttributeSet?
            ) {
                val currentText = fb.document.getText(0, fb.document.length)
                val insertedText = text ?: ""
                val newText = currentText.substring(0, offset) + insertedText + currentText.substring(offset + length)
                if (newText.length <= 100) {
                    super.replace(fb, offset, length, text, attrs)
                } else {
                    // 如果超过100字符，截断到100字符
                    val maxLength = 100 - (currentText.length - length)
                    if (maxLength > 0) {
                        val truncatedText = insertedText.substring(0, minOf(maxLength, insertedText.length))
                        super.replace(fb, offset, length, truncatedText, attrs)
                    }
                }
            }
            
            override fun insertString(
                fb: javax.swing.text.DocumentFilter.FilterBypass,
                offset: Int,
                string: String?,
                attrs: javax.swing.text.AttributeSet?
            ) {
                val currentText = fb.document.getText(0, fb.document.length)
                val insertedText = string ?: ""
                val newText = currentText.substring(0, offset) + insertedText + currentText.substring(offset)
                if (newText.length <= 100) {
                    super.insertString(fb, offset, string, attrs)
                } else {
                    // 如果超过100字符，截断到100字符
                    val maxLength = 100 - currentText.length
                    if (maxLength > 0) {
                        val truncatedText = insertedText.substring(0, minOf(maxLength, insertedText.length))
                        super.insertString(fb, offset, truncatedText, attrs)
                    }
                }
            }
        }
        row2.add(inputField, BorderLayout.CENTER)
        inputField.preferredSize = Dimension(0, 30) // 宽度自适应
        row2.add(addButton, BorderLayout.EAST)
        
        // 第三行：扫描和清除按钮
        val row3 = JPanel(FlowLayout(FlowLayout.LEFT, 5, 5))
        row3.background = UIUtil.getPanelBackground()
        row3.add(scanButton)
        row3.add(clearButton)
        
        toolbar.add(row1)
        toolbar.add(Box.createVerticalStrut(5))
        toolbar.add(row2)
        toolbar.add(Box.createVerticalStrut(5))
        toolbar.add(row3)
        
        // 扫描按钮只在项目模式下显示
        updateScanButtonVisibility()
        
        // TODO列表面板
        todoListPanel.layout = BoxLayout(todoListPanel, BoxLayout.Y_AXIS)
        todoListPanel.background = UIUtil.getPanelBackground()
        // 确保列表面板不会设置不合理的最大尺寸
        todoListPanel.maximumSize = Dimension(Int.MAX_VALUE, Int.MAX_VALUE)
        val scrollPane = JBScrollPane(todoListPanel)
        scrollPane.preferredSize = Dimension(500, 400)
        scrollPane.verticalScrollBarPolicy = JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED
        scrollPane.background = UIUtil.getPanelBackground()
        
        // 主面板背景
        background = UIUtil.getPanelBackground()
        
        add(toolbar, BorderLayout.NORTH)
        add(scrollPane, BorderLayout.CENTER)
        
        border = JBUI.Borders.empty(10)
    }

    private fun setupListeners() {
        // 模式切换
        modeComboBox.addActionListener {
            val newMode = modeComboBox.selectedItem as TodoMode
            if (newMode != currentMode) {
                currentMode = newMode
                currentService = when (newMode) {
                    TodoMode.GLOBAL -> GlobalTodoService.getInstance()
                    TodoMode.PROJECT -> ProjectTodoService(project)
                }
                updateScanButtonVisibility()
                refreshTodos()
            }
        }
        
        // 扫描按钮
        scanButton.addActionListener {
            scanTodos()
        }
        
        // 添加按钮
        addButton.addActionListener {
            addTodo()
        }
        
        // 输入框回车
        inputField.addKeyListener(object : KeyAdapter() {
            override fun keyPressed(e: KeyEvent) {
                if (e.keyCode == KeyEvent.VK_ENTER) {
                    addTodo()
                }
            }
        })
        
        // 清除已完成按钮
        clearButton.addActionListener {
            currentService.clearCompleted()
            refreshTodos()
        }
    }

    private fun addTodo() {
        val content = inputField.text.trim()
        if (content.isNotEmpty()) {
            val priority = priorityComboBox.selectedItem as? Priority ?: Priority.MEDIUM
            val todoType = typeComboBox.selectedItem as? String ?: "TODO"
            currentService.addTodo(content, priority, todoType)
            inputField.text = ""
            refreshTodos()
        }
    }

    private fun deleteTodo(id: String) {
        val result = JOptionPane.showConfirmDialog(
            this,
            "确定要删除这个TODO吗？",
            "确认删除",
            JOptionPane.YES_NO_OPTION
        )
        if (result == JOptionPane.YES_OPTION) {
            currentService.deleteTodo(id)
            refreshTodos()
        }
    }

    private fun refreshTodos() {
        todoListPanel.removeAll()
        val todos = currentService.getAllTodos()
        
        if (todos.isEmpty()) {
            val emptyLabel = JLabel("暂无TODO项")
            emptyLabel.horizontalAlignment = SwingConstants.CENTER
            emptyLabel.foreground = UIUtil.getLabelDisabledForeground()
            todoListPanel.add(emptyLabel)
        } else {
            todos.forEach { todo ->
                val todoItemPanel = createTodoItemPanel(todo)
                todoListPanel.add(todoItemPanel)
                todoListPanel.add(Box.createVerticalStrut(5))
            }
        }
        
        todoListPanel.revalidate()
        todoListPanel.repaint()
    }
    
    private fun createTodoItemPanel(todo: TodoItem): JPanel {
        val panel = JPanel(BorderLayout())
        panel.border = JBUI.Borders.empty(5)
        // 使用主题自适应的背景色
        val baseBackground = UIUtil.getPanelBackground()
        panel.background = if (todo.completed) {
            // 已完成的项目使用稍微不同的背景色，但仍适配主题
            JBColor.namedColor(
                "Table.background",
                JBColor.namedColor("List.background", baseBackground)
            )
        } else {
            baseBackground
        }
        // 固定行高度为40像素
        val fixedHeight = 40
        panel.preferredSize = Dimension(0, fixedHeight)
        panel.minimumSize = Dimension(0, fixedHeight)
        panel.maximumSize = Dimension(Int.MAX_VALUE, fixedHeight)
        
        // 复选框
        val checkBox = JCheckBox()
        checkBox.isSelected = todo.completed
        checkBox.addActionListener {
            currentService.toggleTodo(todo.id)
            refreshTodos()
        }
        
        // 内容标签（可编辑）
        val maxDisplayLength = 40 // 最大显示字符长度
        val displayText = if (todo.content.length > maxDisplayLength) {
            todo.content.substring(0, maxDisplayLength) + "..."
        } else {
            todo.content
        }
        
        val contentLabel = JLabel(displayText)
        // 设置工具提示显示完整内容（始终设置，即使内容没有截断）
        // 转义特殊字符，避免tooltip无法显示
        val tooltipText = todo.content
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
        println("DEBUG: 设置tooltip - content: '${todo.content}', length: ${todo.content.length}")
        println("DEBUG: 转义后tooltip - tooltipText: '$tooltipText'")
        contentLabel.toolTipText = tooltipText
        println("DEBUG: tooltip设置后 - toolTipText: '${contentLabel.toolTipText}', isNull: ${contentLabel.toolTipText == null}")
        // 设置最大宽度，防止影响操作栏（预留操作栏空间）
        contentLabel.maximumSize = Dimension(250, Int.MAX_VALUE)
        contentLabel.preferredSize = Dimension(
            minOf(250, contentLabel.preferredSize.width),
            contentLabel.preferredSize.height
        )
        
        if (todo.completed) {
            contentLabel.text = "<html><strike>$displayText</strike></html>"
            contentLabel.foreground = UIUtil.getLabelDisabledForeground()
        } else {
            contentLabel.foreground = UIUtil.getLabelForeground()
        }
        contentLabel.addMouseListener(object : java.awt.event.MouseAdapter() {
            override fun mouseClicked(e: java.awt.event.MouseEvent) {
                if (e.clickCount == 2) {
                    editTodoContent(todo)
                }
            }
            
            override fun mouseEntered(e: java.awt.event.MouseEvent) {
                println("DEBUG: 鼠标进入 - toolTipText: '${contentLabel.toolTipText}', content: '${todo.content}'")
            }
        })
        
        // 类型标签（不可编辑）
        val typeLabel = JLabel(todo.todoType)
        typeLabel.font = typeLabel.font.deriveFont(java.awt.Font.BOLD, 11f)
        typeLabel.horizontalAlignment = SwingConstants.CENTER
        typeLabel.border = JBUI.Borders.empty(2, 8, 2, 8)
        typeLabel.preferredSize = Dimension(60, 20)
        typeLabel.minimumSize = Dimension(60, 20)
        typeLabel.isOpaque = true
        // 根据类型设置颜色：XXX/BUG/FIXME=红色，TODO/HACK=黄色
        when (todo.todoType.uppercase()) {
            "XXX", "BUG", "FIXME" -> {
                typeLabel.foreground = JBColor(java.awt.Color(0xCC0000), java.awt.Color(0xFF6666)) // 红色
                typeLabel.background = JBColor(java.awt.Color(0xFFE0E0), java.awt.Color(0x4D0000)) // 浅红色背景
            }
            "TODO", "HACK" -> {
                typeLabel.foreground = JBColor(java.awt.Color(0xFF8800), java.awt.Color(0xFFAA44)) // 黄色
                typeLabel.background = JBColor(java.awt.Color(0xFFF0E0), java.awt.Color(0x4D3300)) // 浅黄色背景
            }
            else -> {
                typeLabel.foreground = JBColor(java.awt.Color(0xFF8800), java.awt.Color(0xFFAA44)) // 默认黄色
                typeLabel.background = JBColor(java.awt.Color(0xFFF0E0), java.awt.Color(0x4D3300)) // 浅黄色背景
            }
        }
        
        // 优先级标签（不可编辑）
        val priorityLabel = JLabel(todo.priority.displayName)
        priorityLabel.font = priorityLabel.font.deriveFont(java.awt.Font.BOLD, 11f)
        priorityLabel.horizontalAlignment = SwingConstants.CENTER
        priorityLabel.border = JBUI.Borders.empty(2, 8, 2, 8)
        priorityLabel.preferredSize = Dimension(40, 20)
        priorityLabel.isOpaque = true
        // 根据优先级设置颜色：高=红色，中=黄色，低=绿色
        when (todo.priority) {
            Priority.HIGH -> {
                priorityLabel.foreground = JBColor(java.awt.Color(0xCC0000), java.awt.Color(0xFF6666)) // 红色
                priorityLabel.background = JBColor(java.awt.Color(0xFFE0E0), java.awt.Color(0x4D0000)) // 浅红色背景
            }
            Priority.MEDIUM -> {
                priorityLabel.foreground = JBColor(java.awt.Color(0xFF8800), java.awt.Color(0xFFAA44)) // 黄色
                priorityLabel.background = JBColor(java.awt.Color(0xFFF0E0), java.awt.Color(0x4D3300)) // 浅黄色背景
            }
            Priority.LOW -> {
                priorityLabel.foreground = JBColor(java.awt.Color(0x00AA00), java.awt.Color(0x66FF66)) // 绿色
                priorityLabel.background = JBColor(java.awt.Color(0xE0FFE0), java.awt.Color(0x004D00)) // 浅绿色背景
            }
        }
        
        // 跳转按钮（如果有文件路径）
        val buttonPanel = JPanel(FlowLayout(FlowLayout.RIGHT, 5, 0))
        buttonPanel.background = panel.background
        
        if (todo.filePath != null && todo.lineNumber > 0) {
            val navigateButton = JButton(AllIcons.Ide.ExternalLinkArrowWhite)
            navigateButton.toolTipText = "跳转到代码位置"
            navigateButton.border = JBUI.Borders.empty(2)
            navigateButton.isContentAreaFilled = false
            // 设置按钮尺寸，只显示图标
            navigateButton.preferredSize = Dimension(20, 20)
            navigateButton.minimumSize = Dimension(20, 20)
            navigateButton.maximumSize = Dimension(20, 20)
            navigateButton.addActionListener {
                navigateToCode(todo.filePath, todo.lineNumber)
            }
            buttonPanel.add(navigateButton)
        }
        
        // 删除按钮（使用图标）
        val deleteButton = JButton(AllIcons.General.Delete)
        deleteButton.toolTipText = "删除"
        deleteButton.border = JBUI.Borders.empty(2)
        deleteButton.isContentAreaFilled = false
        // 设置按钮尺寸，只显示图标
        deleteButton.preferredSize = Dimension(20, 20)
        deleteButton.minimumSize = Dimension(20, 20)
        deleteButton.maximumSize = Dimension(20, 20)
        deleteButton.addActionListener {
            deleteTodo(todo.id)
        }
        buttonPanel.add(deleteButton)
        
        // 布局 - 使用BorderLayout确保操作栏始终在右侧
        val leftPanel = JPanel(BorderLayout())
        leftPanel.background = panel.background
        
        val contentPanel = JPanel(FlowLayout(FlowLayout.LEFT, 5, 0))
        contentPanel.background = panel.background
        contentPanel.add(checkBox)
        contentPanel.add(typeLabel)
        contentPanel.add(priorityLabel)
        contentPanel.add(contentLabel)
        
        leftPanel.add(contentPanel, BorderLayout.WEST)
        
        panel.add(leftPanel, BorderLayout.CENTER)
        panel.add(buttonPanel, BorderLayout.EAST)
        
        return panel
    }
    
    private fun editTodoContent(todo: TodoItem) {
        // 创建编辑面板（只编辑内容，优先级不可编辑）
        val newContent = JOptionPane.showInputDialog(
            this,
            "编辑TODO内容:",
            "编辑TODO",
            JOptionPane.PLAIN_MESSAGE,
            null,
            null,
            todo.content
        ) as? String
        
        if (newContent != null && newContent.trim().isNotEmpty() && newContent != todo.content) {
            currentService.updateTodo(todo.withContent(newContent.trim()))
            refreshTodos()
        }
    }
    
    private fun updateScanButtonVisibility() {
        scanButton.isVisible = currentMode == TodoMode.PROJECT
    }
    
    private fun scanTodos() {
        if (currentMode != TodoMode.PROJECT) {
            return
        }
        
        // 显示扫描进度
        val progressDialog = object : JDialog() {
            init {
                title = "扫描TODO"
                isModal = true
                setSize(300, 100)
                setLocationRelativeTo(this@TodoPanel)
                layout = BorderLayout()
                add(JLabel("正在扫描项目中的TODO注释..."), BorderLayout.CENTER)
            }
        }
        
        // 在后台线程中扫描
        Thread {
            try {
                val scanner = TodoScanner(project)
                val scannedTodos = scanner.scanTodos()
                
                // 在EDT中显示选择对话框
                SwingUtilities.invokeLater {
                    progressDialog.dispose()
                    showScanResultDialog(scannedTodos)
                }
            } catch (e: Exception) {
                SwingUtilities.invokeLater {
                    progressDialog.dispose()
                    JOptionPane.showMessageDialog(
                        this,
                        "扫描失败: ${e.message}",
                        "错误",
                        JOptionPane.ERROR_MESSAGE
                    )
                }
            }
        }.start()
        
        progressDialog.isVisible = true
    }
    
    private fun showScanResultDialog(scannedTodos: List<TodoScanner.ScannedTodo>) {
        if (scannedTodos.isEmpty()) {
            JOptionPane.showMessageDialog(
                this,
                "未找到TODO注释",
                "扫描结果",
                JOptionPane.INFORMATION_MESSAGE
            )
            return
        }
        
        // 获取项目源根目录，用于提取包结构
        val projectRootManager = com.intellij.openapi.roots.ProjectRootManager.getInstance(project)
        val sourceRoots = projectRootManager.contentSourceRoots.map { it.path }.toSet()
        
        // 构建树形结构 - 按包/目录结构组织
        // 先按文件路径分组
        val todosByFile = scannedTodos.groupBy { it.filePath }
        val allFilePaths = todosByFile.keys.toList()
        
        // 辅助函数：从文件路径中提取包路径部分（去掉源根和文件名）
        fun extractPackagePath(filePath: String): List<String> {
            // 找到匹配的源根
            val matchedRoot = sourceRoots.find { filePath.startsWith(it) }
            if (matchedRoot == null) {
                // 如果没有匹配的源根，使用完整路径
                val parts = filePath.split("/").filter { it.isNotEmpty() }
                return parts.dropLast(1) // 去掉文件名
            }
            
            // 去掉源根前缀
            val relativePath = filePath.removePrefix(matchedRoot).removePrefix("/")
            val parts = relativePath.split("/").filter { it.isNotEmpty() }
            return parts.dropLast(1) // 去掉文件名，返回包路径部分
        }
        
        // 构建树形结构
        val root = CheckedTreeNode("项目")
        val pathMap = mutableMapOf<List<String>, CheckedTreeNode>()
        val fileMap = mutableMapOf<String, CheckedTreeNode>()
        // 存储节点类型信息：true表示是文件节点，false表示是包/目录节点
        val nodeTypeMap = mutableMapOf<CheckedTreeNode, Boolean>()
        
        // 收集所有包路径，用于判断目录结构
        val allPackagePaths = allFilePaths.map { extractPackagePath(it) }.toSet()
        
        // 辅助函数：获取指定包路径下的所有直接子目录名（只检查目录层级）
        fun getDirectChildDirs(parentPath: List<String>): Set<String> {
            return allPackagePaths.mapNotNull { pkgPath ->
                // 检查pkgPath是否以parentPath为前缀，并且长度至少是parentPath.size + 1
                if (pkgPath.size > parentPath.size && pkgPath.take(parentPath.size) == parentPath) {
                    // 返回直接子目录名（parentPath的下一个元素）
                    pkgPath[parentPath.size]
                } else null
            }.distinct().toSet()
        }
        
        // 递归构建树节点
        // fullPath: 完整的包路径（用于检查子目录）
        fun buildTreePath(parentNode: CheckedTreeNode, fullPath: List<String>, startIdx: Int, fileName: String, filePath: String, todos: List<TodoScanner.ScannedTodo>) {
            if (startIdx >= fullPath.size) {
                // 到达文件层级
                val fileNode = fileMap.getOrPut(filePath) {
                    val node = CheckedTreeNode(fileName)
                    parentNode.add(node)
                    nodeTypeMap[node] = true // 标记为文件节点
                    node
                }
                todos.forEach { todo ->
                    val todoNode = CheckedTreeNode("")
                    todoNode.userObject = todo
                    fileNode.add(todoNode)
                }
                return
            }
            
            // 从startIdx开始，找到第一个需要展开的层级
            var mergeEndIdx = startIdx
            while (mergeEndIdx < fullPath.size) {
                val testPath = fullPath.take(mergeEndIdx + 1)
                val childDirs = getDirectChildDirs(testPath)
                if (childDirs.size > 1) {
                    // 找到展开点
                    break
                }
                mergeEndIdx++
            }
            
            if (mergeEndIdx < fullPath.size) {
                // 找到了展开点
                // 先创建合并的前缀节点（如果有需要合并的部分）
                var actualParent = parentNode
                if (mergeEndIdx > startIdx) {
                    val mergedPath = fullPath.subList(startIdx, mergeEndIdx + 1)
                    val mergedKey = mergedPath.joinToString(".")
                    val mergedNode = pathMap.getOrPut(mergedPath) {
                        val node = CheckedTreeNode(mergedKey)
                        parentNode.add(node)
                        node
                    }
                    actualParent = mergedNode
                } else if (startIdx > 0) {
                    // mergeEndIdx == startIdx，但前面还有路径，需要创建合并前缀
                    val mergedPath = fullPath.take(startIdx)
                    val mergedKey = mergedPath.joinToString(".")
                    val mergedNode = pathMap.getOrPut(mergedPath) {
                        val node = CheckedTreeNode(mergedKey)
                        parentNode.add(node)
                        node
                    }
                    actualParent = mergedNode
                }
                
                // 创建子目录节点
                val nextDir = fullPath[mergeEndIdx + 1]
                val childPath = fullPath.take(mergeEndIdx + 2)
                val childNode = pathMap.getOrPut(childPath) {
                    val node = CheckedTreeNode(nextDir)
                    actualParent.add(node)
                    node
                }
                
                // 递归处理剩余路径
                buildTreePath(childNode, fullPath, mergeEndIdx + 2, fileName, filePath, todos)
            } else {
                // 没有找到展开点，剩余路径全部合并
                val remainingPath = fullPath.subList(startIdx, fullPath.size)
                val mergedKey = remainingPath.joinToString(".")
                val mergedNode = pathMap.getOrPut(remainingPath) {
                    val node = CheckedTreeNode(mergedKey)
                    parentNode.add(node)
                    nodeTypeMap[node] = false // 标记为包/目录节点
                    node
                }
                buildTreePath(mergedNode, fullPath, fullPath.size, fileName, filePath, todos)
            }
        }
        
        // 按文件路径组织TODO
        todosByFile.forEach { (filePath, todos) ->
            val packagePath = extractPackagePath(filePath)
            val fileName = filePath.split("/").lastOrNull() ?: return@forEach
            buildTreePath(root, packagePath, 0, fileName, filePath, todos)
        }
        
        // 创建树模型
        val treeModel = DefaultTreeModel(root)
        
        // 创建带复选框的树
        val tree = CheckboxTree(
            object : CheckboxTree.CheckboxTreeCellRenderer(true) {
                override fun customizeRenderer(
                    tree: JTree?,
                    value: Any?,
                    selected: Boolean,
                    expanded: Boolean,
                    leaf: Boolean,
                    row: Int,
                    hasFocus: Boolean
                ) {
                    val node = value as? CheckedTreeNode ?: return
                    when {
                        node.userObject is TodoScanner.ScannedTodo -> {
                            // TODO项：显示行号和内容（类似图片中的格式）
                            val todo = node.userObject as TodoScanner.ScannedTodo
                            textRenderer.clear()
                            // 行号（灰色，小字体）
                            textRenderer.append("${todo.lineNumber} ", com.intellij.ui.SimpleTextAttributes(com.intellij.ui.SimpleTextAttributes.STYLE_PLAIN, UIUtil.getLabelDisabledForeground()))
                            // 根据实际类型显示标签，使用不同颜色
                            val todoTypeLabel = "${todo.todoType} "
                            val todoTypeColor = when (todo.todoType.uppercase()) {
                                "XXX", "BUG", "FIXME" -> java.awt.Color(0xFF0000) // 红色
                                "TODO", "HACK" -> java.awt.Color(0xFFAA00) // 黄色
                                "NOTE" -> java.awt.Color(0x00AA00) // 绿色
                                else -> java.awt.Color(0xFFAA00) // 默认黄色
                            }
                            textRenderer.append(todoTypeLabel, com.intellij.ui.SimpleTextAttributes(com.intellij.ui.SimpleTextAttributes.STYLE_BOLD, todoTypeColor))
                            // 内容（正常文本）
                            textRenderer.append(todo.content, com.intellij.ui.SimpleTextAttributes.REGULAR_ATTRIBUTES)
                            // TODO项不需要图标
                            // 不设置图标
                        }
                        else -> {
                            // 目录或文件节点
                            textRenderer.clear()
                            
                            // 根据节点类型设置图标
                            val isFile = nodeTypeMap[node] ?: false
                            val nodeIcon: Icon? = if (isFile) {
                                // 文件节点：获取文件类型图标
                                val fileName = node.toString()
                                val fileTypeManager = FileTypeManager.getInstance()
                                val fileType = fileTypeManager.getFileTypeByFileName(fileName)
                                fileType.icon
                            } else {
                                // 包/目录节点：使用包图标
                                AllIcons.Nodes.Package
                            }
                            
                            // 设置图标：尝试多种方式
                            // 方法1: 通过反射调用 setIcon 方法
                            try {
                                val setIconMethod = com.intellij.ui.ColoredTreeCellRenderer::class.java.getMethod("setIcon", javax.swing.Icon::class.java)
                                setIconMethod.invoke(this, nodeIcon)
                            } catch (e: NoSuchMethodException) {
                                // 方法2: 直接设置 icon 字段
                                try {
                                    val baseClass = com.intellij.ui.ColoredTreeCellRenderer::class.java
                                    val iconField = baseClass.getDeclaredField("icon")
                                    iconField.isAccessible = true
                                    iconField.set(this, nodeIcon)
                                } catch (e2: Exception) {
                                    // 方法3: 从当前类向上查找 icon 字段
                                    try {
                                        var clazz: Class<*>? = this.javaClass
                                        while (clazz != null && clazz != Any::class.java) {
                                            try {
                                                val iconField = clazz.getDeclaredField("icon")
                                                iconField.isAccessible = true
                                                iconField.set(this, nodeIcon)
                                                break
                                            } catch (e3: NoSuchFieldException) {
                                                clazz = clazz.superclass
                                            }
                                        }
                                    } catch (e3: Exception) {
                                        // 所有方法都失败
                                    }
                                }
                            } catch (e: Exception) {
                                // 其他异常，尝试直接设置 icon 字段
                                try {
                                    val baseClass = com.intellij.ui.ColoredTreeCellRenderer::class.java
                                    val iconField = baseClass.getDeclaredField("icon")
                                    iconField.isAccessible = true
                                    iconField.set(this, nodeIcon)
                                } catch (e2: Exception) {
                                    // 如果都失败，忽略
                                }
                            }
                            
                            textRenderer.append(node.toString(), com.intellij.ui.SimpleTextAttributes.REGULAR_ATTRIBUTES)
                        }
                    }
                }
            },
            root
        )
        
        // 默认展开所有节点（但用户可以手动折叠）
        expandAllNodes(tree, TreePath(root))
        
        val scrollPane = JBScrollPane(tree)
        scrollPane.preferredSize = Dimension(700, 400)
        
        val result = JOptionPane.showConfirmDialog(
            this,
            scrollPane,
            "选择要添加的TODO (找到 ${scannedTodos.size} 个)",
            JOptionPane.OK_CANCEL_OPTION,
            JOptionPane.PLAIN_MESSAGE
        )
        
        if (result == JOptionPane.OK_OPTION) {
            // 收集所有选中的TODO节点
            val selectedTodos = mutableListOf<TodoScanner.ScannedTodo>()
            collectSelectedTodos(root, selectedTodos)
            
            selectedTodos.forEach { scannedTodo ->
                // 检查是否已存在（避免重复添加）
                val existingTodos = currentService.getAllTodos()
                val exists = existingTodos.any { 
                    it.filePath == scannedTodo.filePath && 
                    it.lineNumber == scannedTodo.lineNumber 
                }
                if (!exists) {
                    val todoItem = TodoItem(
                        content = scannedTodo.content,
                        priority = scannedTodo.priority,
                        todoType = scannedTodo.todoType,
                        filePath = scannedTodo.filePath,
                        lineNumber = scannedTodo.lineNumber
                    )
                    currentService.addTodo(todoItem)
                }
            }
            refreshTodos()
        }
    }
    
    private fun collectSelectedTodos(node: CheckedTreeNode, result: MutableList<TodoScanner.ScannedTodo>) {
        if (node.isChecked && node.userObject is TodoScanner.ScannedTodo) {
            result.add(node.userObject as TodoScanner.ScannedTodo)
        }
        
        for (i in 0 until node.childCount) {
            val child = node.getChildAt(i) as? CheckedTreeNode
            child?.let { collectSelectedTodos(it, result) }
        }
    }
    
    private fun expandAllNodes(tree: JTree, parent: TreePath) {
        val node = parent.lastPathComponent as? javax.swing.tree.TreeNode ?: return
        if (node.childCount >= 0) {
            for (i in 0 until node.childCount) {
                val childPath = parent.pathByAddingChild(node.getChildAt(i))
                expandAllNodes(tree, childPath)
            }
        }
        tree.expandPath(parent)
    }
    
    private data class ScannedTodoItem(val todo: TodoScanner.ScannedTodo)
    
    private fun navigateToCode(filePath: String, lineNumber: Int) {
        try {
            val fileSystem = LocalFileSystem.getInstance()
            val virtualFile = fileSystem.findFileByPath(filePath)
            if (virtualFile != null) {
                // 确保行号有效（至少为1）
                val validLineNumber = maxOf(0, lineNumber - 1) // OpenFileDescriptor使用0-based行号
                
                // 创建文件描述符，指定行号和列号（列号为0表示行首）
                val descriptor = com.intellij.openapi.fileEditor.OpenFileDescriptor(
                    project,
                    virtualFile,
                    validLineNumber,
                    0 // 列号设为0，从行首开始
                )
                
                // 使用navigate方法确保准确跳转并定位光标
                val fileEditorManager = FileEditorManager.getInstance(project)
                val editor = fileEditorManager.openTextEditor(descriptor, true)
                
                // 如果成功打开编辑器，确保光标定位到指定行
                editor?.let {
                    val document = it.document
                    if (validLineNumber < document.lineCount) {
                        val lineStartOffset = document.getLineStartOffset(validLineNumber)
                        it.caretModel.moveToOffset(lineStartOffset)
                        it.scrollingModel.scrollToCaret(com.intellij.openapi.editor.ScrollType.CENTER)
                    }
                }
            } else {
                JOptionPane.showMessageDialog(
                    this,
                    "无法找到文件: $filePath",
                    "错误",
                    JOptionPane.ERROR_MESSAGE
                )
            }
        } catch (e: Exception) {
            JOptionPane.showMessageDialog(
                this,
                "跳转失败: ${e.message}",
                "错误",
                JOptionPane.ERROR_MESSAGE
            )
        }
    }
}

