package ru.pml.loader.agent;

import org.jetbrains.annotations.Nullable;
import ru.pml.core.mixin.v1.MixinConfigRegistrar;
import ru.pml.core.mixin.v1.MixinDiscoveryResult;
import ru.pml.loader.api.Logger;

import java.lang.instrument.Instrumentation;
import java.util.List;

/**
 * Опциональный агент: поднимает настоящий SpongePowered Mixin и регистрирует
 * mixin-конфиги из {@code pml.mod.json}.
 *
 * <p>{@code -javaagent:pml-agent.jar} — и на Bukkit/Paper/Folia работают те же
 * конфиги, без второго, самописного механизма трансформаций.</p>
 */
public final class PmlAgent {

    private static final Logger LOG = new AgentLogger();
    private static Instrumentation instrumentation;

    private PmlAgent() {
    }

    /**
     * Premain entrypoint.
     *
     * @param args аргументы агента
     * @param inst instrumentation
     */
    public static void premain(@Nullable String args, @Nullable Instrumentation inst) {
        start(args, inst);
    }

    /**
     * Agentmain entrypoint.
     *
     * @param args аргументы агента
     * @param inst instrumentation
     */
    public static void agentmain(@Nullable String args, @Nullable Instrumentation inst) {
        start(args, inst);
    }

    private static void start(@Nullable String args, @Nullable Instrumentation inst) {
        instrumentation = inst;
        if (args != null && !args.trim().isEmpty()) {
            LOG.debug("agent args: " + args);
        }
        ClassLoader loader = PmlAgent.class.getClassLoader();

        MixinAgentResult boot = MixinAgentBootstrap.bootstrap(loader);
        if (!boot.ok()) {
            LOG.error("Mixin bootstrap failed: " + boot.detail(), null);
            return;
        }
        LOG.info("Mixin bootstrapped via MixinBootstrap");

        List<String> configs = MixinConfigRegistrar.discover(loader, LOG);
        MixinDiscoveryResult discovery = MixinAgentBootstrap.register(configs, LOG);
        LOG.info("mixin configs: " + discovery);
    }

    /** На случай, когда адаптеру нужна Instrumentation для retransformation. */
    public static @Nullable Instrumentation instrumentation() {
        return instrumentation;
    }
}
