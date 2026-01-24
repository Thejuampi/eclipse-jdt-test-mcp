package com.jdttest.mcp;

import org.eclipse.core.runtime.Plugin;
import org.osgi.framework.BundleContext;

/**
 * OSGi Plugin activator for Eclipse JDT Test MCP Server.
 *
 * <p>This class manages the lifecycle of the MCP server as an OSGi bundle.
 * It follows the Eclipse plugin pattern, extending {@link Plugin} and
 * implementing the OSGi {@code BundleActivator} pattern through the
 * Eclipse runtime.</p>
 *
 * <p>The plugin is responsible for:
 * <ul>
 *   <li>Managing the OSGi bundle lifecycle (start/stop)</li>
 *   <li>Storing the BundleContext for service access</li>
 *   <li>Registering MCP services as OSGi services</li>
 *   <li>Serving as the singleton entry point for the plugin</li>
 * </ul>
 *
 * <p>This plugin is designed to work in an OSGi/Eclipse environment,
 * similar to the javalens approach. The bundle is activated lazily
 * when the first MCP request is received.</p>
 *
 * @see org.eclipse.core.runtime.Plugin
 * @see org.osgi.framework.BundleActivator
 */
public class JdtTestMcpPlugin extends Plugin {

    /**
     * The plug-in ID for this OSGi bundle.
     */
    public static final String PLUGIN_ID = "org.jdttest.mcp.core";

    /**
     * The singleton instance of this plugin.
     */
    private static JdtTestMcpPlugin instance;

    /**
     * The OSGi bundle context for this plugin.
     */
    private volatile BundleContext bundleContext;

    /**
     * Returns the singleton instance of this plugin.
     *
     * <p>This method provides access to the plugin instance from anywhere
     * in the bundle. The instance is set when the bundle is started.</p>
     *
     * @return the singleton plugin instance, or {@code null} if the bundle
     *         has not been started
     */
    public static JdtTestMcpPlugin getInstance() {
        return instance;
    }

    /**
     * Returns the OSGi bundle context for this plugin.
     *
     * <p>The bundle context is available after the bundle has been started
     * and can be used to access OSGi services and interact with the framework.</p>
     *
     * @return the bundle context, or {@code null} if the bundle is not active
     */
    public BundleContext getBundleContext() {
        return bundleContext;
    }

    /**
     * Called by the OSGi framework when this bundle is started.
     *
     * <p>This method initializes the plugin, stores the bundle context,
     * and registers any OSGi services provided by this plugin.</p>
     *
     * @param context the bundle context provided by the OSGi framework
     * @throws Exception if an error occurs during bundle startup
     */
    @Override
    public void start(BundleContext context) throws Exception {
        super.start(context);

        this.bundleContext = context;
        instance = this;

        // Log plugin activation
        logInfo("Eclipse JDT Test MCP Plugin started: " + PLUGIN_ID);

        // Register MCP services (future implementation)
        // registerMcpServices(context);
    }

    /**
     * Called by the OSGi framework when this bundle is stopped.
     *
     * <p>This method cleans up plugin resources, unregisters OSGi services,
     * and clears the bundle context.</p>
     *
     * @param context the bundle context provided by the OSGi framework
     * @throws Exception if an error occurs during bundle shutdown
     */
    @Override
    public void stop(BundleContext context) throws Exception {
        // Unregister MCP services (future implementation)
        // unregisterMcpServices(context);

        instance = null;
        this.bundleContext = null;

        logInfo("Eclipse JDT Test MCP Plugin stopped: " + PLUGIN_ID);

        super.stop(context);
    }

    /**
     * Registers MCP services with the OSGi service registry.
     *
     * <p>This method is called during bundle activation to register
     * services that other bundles can consume.</p>
     *
     * @param context the bundle context for service registration
     */
    private void registerMcpServices(BundleContext context) {
        // Future: Register JdtCompiler as OSGi service
        // Future: Register TestRunner as OSGi service
        // Future: Register CoverageAgent as OSGi service (optional)

        logInfo("MCP services registered with OSGi registry");
    }

    /**
     * Unregisters MCP services from the OSGi service registry.
     *
     * <p>This method is called during bundle deactivation to clean up
     * registered services.</p>
     *
     * @param context the bundle context for service unregistration
     */
    private void unregisterMcpServices(BundleContext context) {
        // Future: Unregister all OSGi services

        logInfo("MCP services unregistered from OSGi registry");
    }

    /**
     * Logs an informational message to stderr.
     *
     * <p>In production, this should use the Eclipse logging framework.
     * For now, we use stderr for simplicity.</p>
     *
     * @param message the message to log
     */
    private void logInfo(String message) {
        System.err.println("[INFO] " + PLUGIN_ID + ": " + message);
        System.err.flush();
    }

    /**
     * Logs an error message to stderr.
     *
     * <p>In production, this should use the Eclipse logging framework.
     * For now, we use stderr for simplicity.</p>
     *
     * @param message the message to log
     */
    private void logError(String message) {
        System.err.println("[ERROR] " + PLUGIN_ID + ": " + message);
        System.err.flush();
    }
}
