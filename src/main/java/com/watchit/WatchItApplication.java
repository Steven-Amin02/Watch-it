package com.watchit;

import com.watchit.cli.AdminMenuController;
import com.watchit.cli.ConsoleIO;
import com.watchit.cli.MovieExplorerController;
import com.watchit.cli.SubscriptionMenuController;
import com.watchit.cli.UserMenuController;
import com.watchit.cli.WatchItCli;
import com.watchit.config.AppConfig;
import com.watchit.config.ApplicationContext;

/**
 * Thin application entry point responsible only for bootstrapping configuration,
 * dependency wiring, and launching the interactive CLI.
 */
public final class WatchItApplication {

    private WatchItApplication() {
    }

    public static void main(String[] args) {
        AppConfig config = AppConfig.loadDefault();
        ApplicationContext context = new ApplicationContext(config);
        context.initialize();

        ConsoleIO io = ConsoleIO.system();
        SubscriptionMenuController subscriptionMenu = new SubscriptionMenuController(
                io,
                context.getSubscriptionService(),
                context.getPaymentService(),
                context.getClock()
        );
        MovieExplorerController movieExplorer = new MovieExplorerController(
                io,
                context.getAuthService(),
                context.getMovieService(),
                context.getWatchService(),
                context.getSubscriptionService(),
                subscriptionMenu
        );
        UserMenuController userMenu = new UserMenuController(
                io,
                context.getAuthService(),
                context.getMovieService(),
                context.getSeriesService(),
                context.getDiscoveryService(),
                context.getWatchService(),
                movieExplorer,
                subscriptionMenu
        );
        AdminMenuController adminMenu = new AdminMenuController(
                io,
                context.getAuthService(),
                context.getMovieService(),
                context.getSeriesService(),
                context.getSubscriptionService(),
                context.getAnalyticsService()
        );

        WatchItCli cli = new WatchItCli(
                io,
                context.getAuthService(),
                userMenu,
                adminMenu,
                subscriptionMenu
        );
        cli.run();
    }
}
