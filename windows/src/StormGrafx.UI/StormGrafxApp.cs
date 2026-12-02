// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Controls;
using Avalonia.Controls.ApplicationLifetimes;
using Avalonia.Themes.Fluent;
using Avalonia.Threading;
using Storm.AuroraFluid.Kit.Icons;
using Storm.AuroraFluid.Kit.Platform;
using Storm.AuroraFluid.Kit.Services;
using Storm.AuroraFluid.Kit.Themes;
using StormGrafx.Core.Localization;
using StormGrafx.UI.Common;
using StormGrafx.UI.Windows;

namespace StormGrafx.UI;

public class StormGrafxApp : Application
{
    public override void Initialize()
    {
        Styles.Add(new FluentTheme());
    }

    public override void OnFrameworkInitializationCompleted()
    {
        AuroraIconCatalog.VerifyZeroDuplicates();

        var uiState = StormGrafxUiState.Instance;
        string savedTheme = uiState.Settings.Theme;
        if (string.IsNullOrWhiteSpace(savedTheme)) savedTheme = AuroraThemeManager.ThemeMidnight;
        string themeKey = savedTheme.Replace("STORM ", "").Trim();

        AuroraAccentKind? parsedAccent = Enum.TryParse<AuroraAccentKind>(uiState.Settings.AccentName, true, out var acc) ? acc : null;
        AuroraTypographyPreset? parsedTypo = Enum.TryParse<AuroraTypographyPreset>(uiState.Settings.TypographyName, true, out var typ) ? typ : null;

        AuroraThemeManager.Instance.ApplyTheme(themeKey, parsedAccent, parsedTypo);
        AuroraTactileFeedbackService.Instance.Enabled = uiState.Settings.UiTactileAudioEnabled;

        if (!string.IsNullOrWhiteSpace(uiState.Settings.Language))
        {
            GrafxLoc.CurrentLanguage = uiState.Settings.Language;
        }

        if (ApplicationLifetime is IClassicDesktopStyleApplicationLifetime desktop)
        {
            var mainWindow = new StormGrafxMainWindow();
            desktop.MainWindow = mainWindow;

            var trayIcon = new TrayIcon { ToolTipText = $"STORM GRAFX {GrafxLoc.AppVersion}" };
            string iconPath = Path.Combine(AppContext.BaseDirectory, "assets", "AppIcon.ico");
            if (File.Exists(iconPath))
            {
                try { trayIcon.Icon = new WindowIcon(iconPath); } catch { }
            }

            var trayMenu = new NativeMenu();
            trayMenu.Items.Add(new NativeMenuItem($"STORM GRAFX {GrafxLoc.AppVersion}") { IsEnabled = false });
            var statusItem = new NativeMenuItem(GrafxLoc.T("TrayReady")) { IsEnabled = false };
            trayMenu.Items.Add(statusItem);
            trayMenu.Items.Add(new NativeMenuItemSeparator());

            var openItem = new NativeMenuItem(GrafxLoc.T("TrayOpenWindow"));
            openItem.Click += (_, _) => AuroraTrayManager.Instance.ShowAndActivate();
            trayMenu.Items.Add(openItem);

            var resumeItem = new NativeMenuItem(GrafxLoc.T("TrayContinue"));
            resumeItem.Click += (_, _) =>
            {
                AuroraTrayManager.Instance.ShowAndActivate();
                if (!StormGrafxUiState.Instance.IsEmulationActive) StormGrafxUiState.Instance.StartEmulation();
                else if (StormGrafxUiState.Instance.IsPaused) StormGrafxUiState.Instance.TogglePause();
            };
            trayMenu.Items.Add(resumeItem);

            var pauseItem = new NativeMenuItem(GrafxLoc.T("TrayPause"));
            pauseItem.Click += (_, _) =>
            {
                if (StormGrafxUiState.Instance.IsEmulationActive && !StormGrafxUiState.Instance.IsPaused)
                {
                    StormGrafxUiState.Instance.TogglePause();
                }
            };
            trayMenu.Items.Add(pauseItem);

            var settingsItem = new NativeMenuItem(GrafxLoc.T("TraySettings"));
            settingsItem.Click += (_, _) =>
            {
                AuroraTrayManager.Instance.ShowAndActivate();
                StormGrafxUiState.Instance.SetNavSection(NavSectionKind.Settings);
            };
            trayMenu.Items.Add(settingsItem);

            trayMenu.Items.Add(new NativeMenuItemSeparator());
            var exitItem = new NativeMenuItem(GrafxLoc.T("TrayExit"));
            exitItem.Click += (_, _) =>
            {
                StormGrafxUiState.Instance.StopEmulation();
                AuroraTrayManager.Instance.RequestExit();
            };
            trayMenu.Items.Add(exitItem);
            trayIcon.Menu = trayMenu;

            void RefreshTrayMenu()
            {
                Dispatcher.UIThread.Post(() =>
                {
                    var state = StormGrafxUiState.Instance;
                    bool active = state.IsEmulationActive;
                    bool paused = state.IsPaused;

                    if (active && state.SelectedRom != null)
                    {
                        statusItem.Header = paused
                            ? $"{state.SelectedRom.Title} ({GrafxLoc.T("MenuPause")})"
                            : state.SelectedRom.Title;
                    }
                    else
                    {
                        statusItem.Header = GrafxLoc.T("TrayReady");
                    }

                    openItem.Header = GrafxLoc.T("TrayOpenWindow");
                    resumeItem.Header = GrafxLoc.T("TrayContinue");
                    resumeItem.IsEnabled = !active || paused || state.SelectedRom != null;
                    pauseItem.Header = GrafxLoc.T("TrayPause");
                    pauseItem.IsEnabled = active && !paused;
                    settingsItem.Header = GrafxLoc.T("TraySettings");
                    exitItem.Header = GrafxLoc.T("TrayExit");
                });
            }

            AuroraLocalizationService.Instance.SetLanguageCode(GrafxLoc.CurrentLanguage);
            GrafxLoc.LanguageChanged += lang =>
            {
                AuroraLocalizationService.Instance.SetLanguageCode(lang);
                RefreshTrayMenu();
            };
            uiState.EmulationStarted += _ => RefreshTrayMenu();
            uiState.EmulationStopped += RefreshTrayMenu;
            uiState.StateChanged += RefreshTrayMenu;
            RefreshTrayMenu();

            TrayIcon.SetIcons(this, new TrayIcons { trayIcon });
            AuroraTrayManager.Instance.AttachToWindow(
                mainWindow,
                "STORM GRAFX",
                GrafxLoc.AppVersion,
                trayIcon,
                onShowRequested: () =>
                {
                    StormGrafxUiState.Instance.SetHiddenToTray(false);
                    mainWindow.Activate();
                },
                shouldHideToTray: () => StormGrafxUiState.Instance.Settings.MinimizeToTrayOnClose);

            mainWindow.Closing += (_, _) =>
            {
                if (!AuroraTrayManager.Instance.IsExitRequestedFromTray && StormGrafxUiState.Instance.Settings.MinimizeToTrayOnClose)
                {
                    StormGrafxUiState.Instance.SetHiddenToTray(true);
                }
                else
                {
                    StormGrafxUiState.Instance.StopEmulation();
                    StormGrafxUiState.Instance.Emulator.Dispose();
                }
            };
        }

        base.OnFrameworkInitializationCompleted();
    }
}
