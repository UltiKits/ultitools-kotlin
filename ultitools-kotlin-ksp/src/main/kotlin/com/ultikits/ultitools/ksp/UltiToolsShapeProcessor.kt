package com.ultikits.ultitools.ksp

import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.processing.SymbolProcessor
import com.google.devtools.ksp.processing.SymbolProcessorEnvironment
import com.google.devtools.ksp.symbol.ClassKind
import com.google.devtools.ksp.symbol.KSAnnotated
import com.google.devtools.ksp.symbol.KSAnnotation
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSDeclaration
import com.google.devtools.ksp.symbol.KSDeclarationContainer
import com.google.devtools.ksp.symbol.KSFunctionDeclaration
import com.google.devtools.ksp.symbol.KSType
import com.google.devtools.ksp.symbol.Modifier

/**
 * Compile-time counterpart of the library's runtime shape checks.
 *
 * KSP sees the source declarations before the all-open compiler plugin modifies them, so the
 * Gradle plugin passes `ultitools.allOpen=true` when it enables all-open; that option suppresses
 * the final-class and final-method checks, which all-open makes moot. Every other rule mirrors
 * `EntityShapeChecks`, `ConfigShapeChecks`, `ObjectUsageChecks`, `AopDiagnostics` and
 * `SuspendCallbackChecks`.
 */
class UltiToolsShapeProcessor(environment: SymbolProcessorEnvironment) : SymbolProcessor {

    private val logger: KSPLogger = environment.logger
    private val options: Map<String, String> = environment.options
    private val allOpen = options["ultitools.allOpen"]?.toBoolean() ?: false
    private val checkEntities = options.flag("ultitools.checkEntities")
    private val checkConfigs = options.flag("ultitools.checkConfigs")
    private val checkObjects = options.flag("ultitools.checkObjects")
    private val checkAop = options.flag("ultitools.checkAop")
    private val checkCallbacks = options.flag("ultitools.checkCallbacks")

    override fun process(resolver: Resolver): List<KSAnnotated> {
        for (declaration in resolver.allClasses()) {
            if (checkEntities) {
                checkEntity(declaration)
            }
            if (checkConfigs) {
                checkConfig(declaration)
            }
            if (checkObjects) {
                checkObjects(declaration)
            }
            if (checkAop) {
                checkAop(declaration)
            }
            if (checkCallbacks) {
                checkCallbacks(declaration)
            }
        }
        return emptyList()
    }

    private fun checkEntity(type: KSClassDeclaration) {
        if (!type.has(TABLE)) {
            return
        }
        if (type.classKind == ClassKind.OBJECT) {
            report(
                type,
                "the entity is an object declaration",
                "declare a class with a no-arg constructor instead; an object cannot be allocated per row",
            )
            return
        }
        for (property in type.getAllProperties().filter { it.has(COLUMN) }) {
            if (property.isDelegated()) {
                report(
                    property,
                    "the column stores its value in a delegated backing field",
                    "declare it as a plain `var`; the data layer reads the field named after the property",
                )
            } else if (!property.isMutable) {
                report(
                    property,
                    "the column compiles to a final field (a `val`)",
                    "declare it `var`: updates copy fields and would silently drop a final one",
                )
            }
        }
        if (!type.hasUsableNoArgConstructor()) {
            report(
                type,
                "the entity has no usable no-arg constructor",
                "give every property a default so Kotlin emits one, or add a secondary no-arg constructor; " +
                    "Gson otherwise bypasses the constructor and loses its defaults and non-null checks",
            )
        }
    }

    private fun checkConfig(type: KSClassDeclaration) {
        if (!type.has(CONFIG_ENTITY) && !type.isSubtypeOf(ABSTRACT_CONFIG_ENTITY)) {
            return
        }
        for (property in type.getAllProperties().filter { it.has(CONFIG_ENTRY) }) {
            if (property.isDelegated()) {
                report(
                    property,
                    "the property stores its value in a delegated backing field",
                    "the configuration layer binds a plain field, not a delegate; declare the setting as a plain " +
                        "`var` and keep delegated properties out of the configuration class",
                )
            } else if (!property.isMutable) {
                report(
                    property,
                    "the setting compiles to a final field (a `val`)",
                    "declare it `var`: the configuration layer writes the backing field, and a final one is not a " +
                        "meaningful setting",
                )
            }
        }
    }

    private fun checkObjects(type: KSClassDeclaration) {
        if (type.classKind == ClassKind.OBJECT) {
            if (type.isSubtypeOf(ULTITOOLS_PLUGIN)) {
                report(
                    type,
                    "the module main class is written as an object declaration",
                    "declare it as a class with a no-arg constructor; only container beans are served through " +
                        "the BeanInstantiationExtension, and this type is constructed outside the bean container",
                )
            }
            if (type.has(CONFIG_ENTITY)) {
                report(
                    type,
                    "the @ConfigEntity configuration entity is written as an object declaration",
                    "declare it as a class with a no-arg constructor; it is constructed outside the bean container",
                )
            }
            if (type.has(CONFIGURATION)) {
                report(
                    type,
                    "the @Configuration class is written as an object declaration",
                    "declare it as a class with a no-arg constructor; it is constructed outside the bean container",
                )
            }
        }
        val contextEntry = type.annotation(CONTEXT_ENTRY) ?: return
        val target = contextEntry.arguments.firstOrNull()?.value as? KSType ?: return
        val targetClass = target.declaration as? KSClassDeclaration ?: return
        if (targetClass.classKind == ClassKind.OBJECT) {
            report(
                type,
                "the @ContextEntry target is written as an object declaration",
                "declare the target as a class with a no-arg constructor; it is constructed outside the bean container",
            )
        }
    }

    private fun checkAop(type: KSClassDeclaration) {
        val classAnnotated = type.has(TRANSACTIONAL) || type.has(EXCEPTION_CATCH)
        val methods = type.declarations
            .filterIsInstance<KSFunctionDeclaration>()
            .filter { it.has(TRANSACTIONAL) || it.has(EXCEPTION_CATCH) }
            .toList()
        if (!classAnnotated && methods.isEmpty()) {
            return
        }
        if (classAnnotated && !allOpen && type.classKind == ClassKind.CLASS && type.isFinalClass()) {
            report(
                type,
                "the class is a Kotlin class, and Kotlin classes are final by default, so no proxy can be generated",
                "declare it 'open class ${type.simpleName.asString()}', or apply the Kotlin all-open compiler plugin " +
                    "with this framework's AOP annotations as marker annotations",
            )
        }
        for (method in methods) {
            if (method.isSuspend()) {
                report(
                    method,
                    "the method is a suspend function, so an inheritance-based interceptor cannot advise it",
                    "make the method non-suspend, or move the transactional or exception-handled work into a " +
                        "regular method the coroutine calls",
                )
            } else if (!allOpen && method.isFinalFunction()) {
                report(
                    method,
                    "the method is final (Kotlin's default), so a proxy cannot override it",
                    "declare it 'open fun' (or make the enclosing class open)",
                )
            }
        }
    }

    private fun checkCallbacks(type: KSClassDeclaration) {
        for (method in type.declarations.filterIsInstance<KSFunctionDeclaration>()) {
            if (!method.isSuspend()) {
                continue
            }
            val roles = CALLBACKS.filter { (annotation, _) -> method.has(annotation) }.map { (_, role) -> role }
            if (roles.isEmpty()) {
                continue
            }
            report(
                method,
                "the method is a suspend function, so the framework cannot invoke it as ${roles.joinToString(" or ")}",
                "declare it as a normal fun and launch a coroutine from it: the framework calls these methods " +
                    "reflectively and passes no Continuation, so a suspend method would never resume",
            )
        }
    }

    private fun KSClassDeclaration.hasUsableNoArgConstructor(): Boolean {
        val primary = primaryConstructor ?: return true
        if (primary.parameters.isEmpty() || primary.parameters.all { it.hasDefault }) {
            return true
        }
        return declarations
            .filterIsInstance<KSFunctionDeclaration>()
            .any { it.simpleName.asString() == "<init>" && it.parameters.isEmpty() }
    }

    private fun KSClassDeclaration.isSubtypeOf(qualifiedName: String): Boolean {
        val visited = mutableSetOf<String>()
        fun walk(type: KSType): Boolean {
            val declaration = type.declaration as? KSClassDeclaration ?: return false
            val name = declaration.qualifiedName?.asString() ?: return false
            if (name == qualifiedName) {
                return true
            }
            if (!visited.add(name)) {
                return false
            }
            return declaration.superTypes.any { walk(it.resolve()) }
        }
        return superTypes.any { walk(it.resolve()) }
    }

    private fun KSClassDeclaration.isFinalClass(): Boolean =
        modifiers.contains(Modifier.FINAL) ||
            (!modifiers.contains(Modifier.OPEN) && !modifiers.contains(Modifier.ABSTRACT))

    private fun KSFunctionDeclaration.isFinalFunction(): Boolean {
        if (modifiers.contains(Modifier.FINAL)) {
            return true
        }
        return !modifiers.contains(Modifier.OPEN) &&
            !modifiers.contains(Modifier.ABSTRACT) &&
            !modifiers.contains(Modifier.OVERRIDE)
    }

    private fun KSFunctionDeclaration.isSuspend(): Boolean = modifiers.contains(Modifier.SUSPEND)

    private fun KSAnnotated.has(qualifiedName: String): Boolean =
        annotations.any { it.qualifiedName() == qualifiedName }

    private fun KSAnnotated.annotation(qualifiedName: String): KSAnnotation? =
        annotations.firstOrNull { it.qualifiedName() == qualifiedName }

    private fun KSAnnotation.qualifiedName(): String? =
        annotationType.resolve().declaration.qualifiedName?.asString()

    private fun report(symbol: KSDeclaration, message: String, remedy: String) {
        logger.error("${symbol.location()}: $message $remedy", symbol)
    }

    private fun KSDeclaration.location(): String {
        if (this is KSClassDeclaration) {
            return qualifiedName?.asString() ?: simpleName.asString()
        }
        var owner: KSDeclaration? = parentDeclaration
        while (owner != null && owner !is KSClassDeclaration) {
            owner = owner.parentDeclaration
        }
        val ownerName = (owner as? KSClassDeclaration)?.qualifiedName?.asString() ?: "<unknown>"
        return "$ownerName#${simpleName.asString()}"
    }

    private fun Map<String, String>.flag(name: String): Boolean =
        this[name]?.toBoolean() ?: true

    private companion object {
        const val TABLE = "com.ultikits.ultitools.annotations.Table"
        const val COLUMN = "com.ultikits.ultitools.annotations.Column"
        const val CONFIG_ENTITY = "com.ultikits.ultitools.annotations.ConfigEntity"
        const val CONFIG_ENTRY = "com.ultikits.ultitools.annotations.ConfigEntry"
        const val CONFIGURATION = "com.ultikits.ultitools.annotations.Configuration"
        const val CONTEXT_ENTRY = "com.ultikits.ultitools.annotations.ContextEntry"
        const val TRANSACTIONAL = "com.ultikits.ultitools.annotations.Transactional"
        const val EXCEPTION_CATCH = "com.ultikits.ultitools.annotations.ExceptionCatch"
        const val ABSTRACT_CONFIG_ENTITY = "com.ultikits.ultitools.abstracts.AbstractConfigEntity"
        const val ULTITOOLS_PLUGIN = "com.ultikits.ultitools.abstracts.UltiToolsPlugin"

        val CALLBACKS = listOf(
            "com.ultikits.ultitools.annotations.command.CmdMapping" to "@CmdMapping command body",
            "com.ultikits.ultitools.annotations.Scheduled" to "@Scheduled task",
            "com.ultikits.ultitools.annotations.PostConstruct" to "@PostConstruct callback",
            "com.ultikits.ultitools.annotations.PreDestroy" to "@PreDestroy callback",
            "com.ultikits.ultitools.annotations.Autowired" to "@Autowired method",
        )
    }
}

/** Every class declaration in the compilation, including nested declarations. */
private fun Resolver.allClasses(): Sequence<KSClassDeclaration> =
    getAllFiles()
        .flatMap { it.declarations }
        .flatMap { flattenDeclaration(it) }

private fun flattenDeclaration(declaration: KSDeclaration): Sequence<KSClassDeclaration> {
    val self = if (declaration is KSClassDeclaration) sequenceOf(declaration) else emptySequence()
    val children = (declaration as? KSDeclarationContainer)?.declarations
        ?.flatMap { flattenDeclaration(it) }
        ?: emptySequence()
    return self + children
}
