// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Controls;
using Avalonia.Controls.Shapes;
using Avalonia.Input;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Platform.Storage;
using Avalonia.Threading;
using Storm.AuroraFluid.Kit.Icons;
using Storm.AuroraFluid.Kit.Services;
using StormGrafx.Core.Configuration;
using StormGrafx.Core.Engine;
using StormGrafx.Core.Library;
using StormGrafx.Core.Localization;
using StormGrafx.Core.Native;
using StormGrafx.Core.Paths;
using StormGrafx.Core.Subsystems;
using StormGrafx.UI.Common;

namespace StormGrafx.UI.Views.Emulation;

/// <summary>
/// Single-screen NEC emulation viewport for all 11 NEC systems with SkiaSharp GPU shaders,
/// 24 NEC 3D console/computer skins, 6-button Avenue Pad 6 / FX-PAD overlay,
/// NEC keyboard pass-through, NEC mouse forwarding, media swap, live STORM COMPILER telemetry,
/// pre-launch BIOS missing prompt, 3D boot splash, and quick-action HUD bar.
/// </summary>
public class SingleScreenSessionView : Grid
{
    private readonly Border _hudBar;
    private readonly TextBlock _statsText;
    private readonly TextBlock _ffText;
    private readonly Button _ffBtn;
    private readonly TextBlock _skinLabel;
    private readonly Button _skinBtn;
    private readonly TextBlock _ovLabel;
    private readonly Button _ovBtn;
    private readonly TextBlock _mediaLabel;
    private readonly Button _mediaBtn;
    private readonly TextBlock _kbLabel;
    private readonly Button _kbBtn;
    private readonly TextBlock _rwLabel;
    private readonly Button _rwBtn;
    private readonly TextBlock _fsLabel;
    private readonly Button _fsBtn;
    private readonly TextBlock _svLabel;
    private readonly Button _svBtn;
    private readonly TextBlock _ldLabel;
    private readonly Button _ldBtn;
    private readonly TextBlock _ssLabel;
    private readonly Button _ssBtn;
    private readonly TextBlock _psLabel;
    private readonly Button _psBtn;
    private readonly TextBlock _exLabel;
    private readonly Button _exBtn;
    private readonly List<TextBlock> _collapsibleHudLabels = [];
    private readonly Grid _stageHost;
    private readonly Image _chassisImage;
    private readonly SkiaLcdViewportControl _lcdViewport;
    private readonly Canvas _cursorOverlayCanvas;
    private readonly Grid _cursorReticle;
    private readonly Image _overlayImage;
    private readonly Border _rightStickBadge;
    private readonly TextBlock _rightStickBadgeText;
    private readonly Border _biosPromptBanner;
    private readonly TextBlock _biosPromptTitle;
    private readonly TextBlock _biosPromptDetails;
    private readonly TextBlock _biosImportBtnText;
    private readonly TextBlock _biosSettingsBtnText;
    private readonly Grafx3DBootOverlay _bootSplash;
    private readonly EmulationPauseOverlay _pauseOverlay;
    private readonly DispatcherTimer _uiTimer;
    private bool _fgLoopActive;
    private bool _fgLoopScheduled;

    // Live RetroAchievements HUD overlays
    private readonly Border _raBannerCard;
    private readonly TextBlock _raBannerTitle;
    private readonly TextBlock _raBannerSub;
    private readonly DispatcherTimer _raBannerTimer;

    private readonly Border _raToastCard;
    private readonly TextBlock _raToastBadge;
    private readonly TextBlock _raToastTitle;
    private readonly TextBlock _raToastDesc;
    private readonly DispatcherTimer _raToastTimer;

    private readonly Border _raChallengePill;
    private readonly TextBlock _raChallengeText;
    private readonly Border _raMeasuredPill;
    private readonly TextBlock _raMeasuredText;
    private readonly DispatcherTimer _raMeasuredTimer;
    private readonly Border _raLeaderboardPill;
    private readonly TextBlock _raLeaderboardText;
    private readonly DispatcherTimer _raLeaderboardTimer;

    private int _lcdW;
    private int _lcdH;
    private Rect _lastViewportRect;

    private StormPlatform _lastSkinPlatform = StormPlatform.None;
    private string _lastSkinKey = string.Empty;
    private uint _lastOverlayMask = uint.MaxValue;
    private string _lastOverlayKey = string.Empty;
    private string _lastQuickActionSig = string.Empty;
    private float _lastOverlayRx;
    private float _lastOverlayRy;
    private bool _lastKnownFastForward;
    private bool _lastKnownRewind;
    private List<OverlayHitbox> _hitboxes = [];
    private List<OverlayActionHitbox> _quickActionHitboxes = [];
    private OverlayQuickAction? _pressedQuickAction;
    private readonly StormSpeedRadialWheelOverlay _speedRadialWheel;
    private readonly SpeedHotkeyGestureHandler _ffHudGesture;
    private readonly SpeedHotkeyGestureHandler _rwHudGesture;
    private readonly SpeedHotkeyGestureHandler _ffOverlayGesture;
    private readonly SpeedHotkeyGestureHandler _rwOverlayGesture;
    private DispatcherTimer? _overlayHoldTimer;
    private Point _lastQuickActionAnchor;
    private uint _keyboardMask;
    private uint _pointerOverlayMask;
    private int _activeSlot;
    private bool _isPointerDownOnOverlay;
    private bool _necKeyboardOverride;
    private Point? _lastMousePos;
    private StormPlatform _lastMissingBiosPlatform = StormPlatform.None;

    public SingleScreenSessionView()
    {
        Background = Brushes.Black;
        Focusable = true;
        RowDefinitions = new RowDefinitions("Auto,*");

        // Top HUD Bar
        _hudBar = new Border
        {
            MinHeight = 38,
            Background = new SolidColorBrush(Color.FromArgb(230, 12, 16, 28)),
            BorderBrush = new SolidColorBrush(Color.FromArgb(55, 255, 255, 255)),
            BorderThickness = new Thickness(0, 0, 0, 1),
            Padding = new Thickness(10, 4)
        };
        var hudGrid = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto"), ColumnSpacing = 10 };

        var actionsWrap = new WrapPanel { Orientation = Orientation.Horizontal, VerticalAlignment = VerticalAlignment.Center };
        var skinBtn = CreateHudPill(AuroraIconKind.ShaderPrism, GrafxLoc.T("HudSkinBtn"), Color.Parse("#FF5500"), CyclePlatformSkin);
        _skinBtn = skinBtn.Btn;
        _skinLabel = skinBtn.Label;
        actionsWrap.Children.Add(skinBtn.Btn);

        var ovBtn = CreateHudPill(AuroraIconKind.DualScreenLayout, GrafxLoc.T("HudOverlayBtn"), Color.Parse("#7C3AED"), ToggleControlsDeck);
        _ovBtn = ovBtn.Btn;
        _ovLabel = ovBtn.Label;
        _collapsibleHudLabels.Add(ovBtn.Label);
        actionsWrap.Children.Add(ovBtn.Btn);

        var mediaBtn = CreateHudPill(AuroraIconKind.ImportBox, GrafxLoc.T("MediaSwapTitle"), Color.Parse("#0EA5E9"), () => _ = PickAndSwapMediaAsync(0));
        _mediaBtn = mediaBtn.Btn;
        _mediaLabel = mediaBtn.Label;
        _collapsibleHudLabels.Add(mediaBtn.Label);
        actionsWrap.Children.Add(mediaBtn.Btn);

        var kbBtn = CreateHudPill(AuroraIconKind.GamepadController, GrafxLoc.T("KeyToggleKbLabel"), Color.Parse("#10B981"), ToggleNecKeyboardMode);
        _kbBtn = kbBtn.Btn;
        _kbLabel = kbBtn.Label;
        _collapsibleHudLabels.Add(kbBtn.Label);
        actionsWrap.Children.Add(kbBtn.Btn);

        var rwBtn = CreateHudPill(AuroraIconKind.RewindVortex, GrafxLoc.T("HudRewindBtn"), Color.Parse("#38BDF8"), null);
        _rwBtn = rwBtn.Btn;
        _rwLabel = rwBtn.Label;
        _collapsibleHudLabels.Add(rwBtn.Label);
        actionsWrap.Children.Add(rwBtn.Btn);

        var ffPair = CreateHudPill(AuroraIconKind.FastForwardBolt, GrafxLoc.Format("HudFastForwardFmt", 1.0f), Color.Parse("#F59E0B"), null);
        _ffBtn = ffPair.Btn;
        _ffText = ffPair.Label;
        actionsWrap.Children.Add(ffPair.Btn);

        var fsBtn = CreateHudPill(AuroraIconKind.FullScreenExpand, GrafxLoc.T("HudFullscreenBtn"), Color.Parse("#06B6D4"), () => StormGrafxUiState.Instance.RequestToggleFullscreen());
        _fsBtn = fsBtn.Btn;
        _fsLabel = fsBtn.Label;
        _collapsibleHudLabels.Add(fsBtn.Label);
        actionsWrap.Children.Add(fsBtn.Btn);

        var svBtn = CreateHudPill(AuroraIconKind.SaveSlotRibbon, GrafxLoc.T("HudSaveStateBtn"), Color.Parse("#10B981"), () => PerformQuickSave(_activeSlot));
        _svBtn = svBtn.Btn;
        _svLabel = svBtn.Label;
        _collapsibleHudLabels.Add(svBtn.Label);
        actionsWrap.Children.Add(svBtn.Btn);

        var ldBtn = CreateHudPill(AuroraIconKind.LoadSlotArrow, GrafxLoc.T("HudLoadStateBtn"), Color.Parse("#38BDF8"), () => PerformQuickLoad(_activeSlot));
        _ldBtn = ldBtn.Btn;
        _ldLabel = ldBtn.Label;
        _collapsibleHudLabels.Add(ldBtn.Label);
        actionsWrap.Children.Add(ldBtn.Btn);

        var ssBtn = CreateHudPill(AuroraIconKind.ScreenshotCamera, GrafxLoc.T("HudScreenshotBtn"), Color.Parse("#EC4899"), TakeScreenshot);
        _ssBtn = ssBtn.Btn;
        _ssLabel = ssBtn.Label;
        _collapsibleHudLabels.Add(ssBtn.Label);
        actionsWrap.Children.Add(ssBtn.Btn);

        var psBtn = CreateHudPill(AuroraIconKind.PauseTwin, GrafxLoc.T("HudPauseBtn"), Color.Parse("#F59E0B"), TogglePauseMenu);
        _psBtn = psBtn.Btn;
        _psLabel = psBtn.Label;
        _collapsibleHudLabels.Add(psBtn.Label);
        actionsWrap.Children.Add(psBtn.Btn);

        var exBtn = CreateHudPill(AuroraIconKind.StopOctagon, GrafxLoc.T("HudExitBtn"), Color.Parse("#EF4444"), () => StormGrafxUiState.Instance.StopEmulation());
        _exBtn = exBtn.Btn;
        _exLabel = exBtn.Label;
        _collapsibleHudLabels.Add(exBtn.Label);
        actionsWrap.Children.Add(exBtn.Btn);

        hudGrid.Children.Add(actionsWrap);

        _statsText = new TextBlock
        {
            Text = "59.9 FPS",
            FontSize = 11,
            FontWeight = FontWeight.SemiBold,
            Foreground = new SolidColorBrush(Color.Parse("#CBD5E1")),
            HorizontalAlignment = HorizontalAlignment.Right,
            VerticalAlignment = VerticalAlignment.Center,
            IsVisible = StormGrafxUiState.Instance.Settings.ShowFpsOverlay
        };
        hudGrid.Children.Add(_statsText);
        Grid.SetColumn(_statsText, 1);

        _hudBar.Child = hudGrid;
        Children.Add(_hudBar);

        PropertyChanged += (_, ch) =>
        {
            if (ch.Property == BoundsProperty && Bounds.Width > 0)
            {
                bool compact = Bounds.Width < 1180;
                foreach (var lbl in _collapsibleHudLabels) lbl.IsVisible = !compact;
            }
        };

        // Stage Viewport
        _stageHost = new Grid { ClipToBounds = true, Background = new SolidColorBrush(Color.Parse("#070911")) };
        _chassisImage = new Image { Stretch = Stretch.Fill, IsHitTestVisible = false };
        _lcdViewport = new SkiaLcdViewportControl
        {
            HorizontalAlignment = HorizontalAlignment.Left,
            VerticalAlignment = VerticalAlignment.Top,
            IsHitTestVisible = false
        };
        _overlayImage = new Image { Stretch = Stretch.Fill, Cursor = new Cursor(StandardCursorType.Hand) };

        _overlayImage.PointerPressed += OnOverlayPointerPressed;
        _overlayImage.PointerMoved += OnOverlayPointerMoved;
        _overlayImage.PointerReleased += OnOverlayPointerReleased;
        _overlayImage.PointerCaptureLost += (_, _) => ReleaseOverlayButtons();

        _stageHost.Children.Add(_chassisImage);
        _stageHost.Children.Add(_lcdViewport);

        _cursorOverlayCanvas = new Canvas { IsHitTestVisible = false };
        _cursorReticle = CreateMouseCursorReticle();
        _cursorReticle.IsVisible = false;
        _cursorOverlayCanvas.Children.Add(_cursorReticle);
        _stageHost.Children.Add(_cursorOverlayCanvas);

        _stageHost.Children.Add(_overlayImage);

        _rightStickBadgeText = new TextBlock
        {
            FontSize = 11,
            FontWeight = FontWeight.SemiBold,
            Foreground = new SolidColorBrush(Color.Parse("#BAE6FD"))
        };
        _rightStickBadge = new Border
        {
            IsVisible = false,
            IsHitTestVisible = false,
            HorizontalAlignment = HorizontalAlignment.Left,
            VerticalAlignment = VerticalAlignment.Top,
            Margin = new Thickness(14),
            Padding = new Thickness(9, 4),
            CornerRadius = new CornerRadius(8),
            Background = new SolidColorBrush(Color.FromArgb(205, 11, 15, 25)),
            BorderBrush = new SolidColorBrush(Color.FromArgb(140, 56, 189, 248)),
            BorderThickness = new Thickness(1),
            Child = _rightStickBadgeText
        };
        _stageHost.Children.Add(_rightStickBadge);

        // Pre-launch / Runtime BIOS Missing Warning Banner
        _biosPromptTitle = new TextBlock { FontSize = 13, FontWeight = FontWeight.Bold, Foreground = Brushes.White, TextWrapping = TextWrapping.Wrap };
        _biosPromptDetails = new TextBlock { FontSize = 11.5, Foreground = new SolidColorBrush(Color.Parse("#FECACA")), TextWrapping = TextWrapping.Wrap };
        _biosImportBtnText = new TextBlock { Text = GrafxLoc.T("BiosImportBtn"), FontSize = 11.5, FontWeight = FontWeight.Bold, Foreground = Brushes.White, VerticalAlignment = VerticalAlignment.Center };
        _biosSettingsBtnText = new TextBlock { Text = GrafxLoc.T("MenuSettings"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = Brushes.White, VerticalAlignment = VerticalAlignment.Center };

        var biosImportBtn = new Button
        {
            Height = 32,
            Padding = new Thickness(12, 4),
            Background = new SolidColorBrush(Color.Parse("#EF4444")),
            BorderThickness = new Thickness(0),
            CornerRadius = new CornerRadius(8),
            Cursor = new Cursor(StandardCursorType.Hand),
            Content = _biosImportBtnText
        };
        biosImportBtn.Click += async (_, _) => await ImportBiosAndRetryAsync();

        var biosSettingsBtn = new Button
        {
            Height = 32,
            Padding = new Thickness(12, 4),
            Background = new SolidColorBrush(Color.FromArgb(80, 255, 255, 255)),
            BorderBrush = new SolidColorBrush(Color.FromArgb(140, 255, 255, 255)),
            BorderThickness = new Thickness(1),
            CornerRadius = new CornerRadius(8),
            Cursor = new Cursor(StandardCursorType.Hand),
            Content = _biosSettingsBtnText
        };
        biosSettingsBtn.Click += (_, _) =>
        {
            _biosPromptBanner.IsVisible = false;
            StormGrafxUiState.Instance.RequestSettingsTab(0);
        };

        var biosDismissBtn = new Button
        {
            Height = 32,
            Padding = new Thickness(10, 4),
            Background = Brushes.Transparent,
            BorderThickness = new Thickness(0),
            Cursor = new Cursor(StandardCursorType.Hand),
            Content = new AuroraVectorIcon { Kind = AuroraIconKind.WindowClose, Size = 14 }
        };
        biosDismissBtn.Click += (_, _) => _biosPromptBanner.IsVisible = false;

        var biosActions = new WrapPanel { Orientation = Orientation.Horizontal, VerticalAlignment = VerticalAlignment.Center };
        biosImportBtn.Margin = new Thickness(0, 0, 8, 4);
        biosSettingsBtn.Margin = new Thickness(0, 0, 8, 4);
        biosActions.Children.Add(biosImportBtn);
        biosActions.Children.Add(biosSettingsBtn);
        biosActions.Children.Add(biosDismissBtn);

        _biosPromptBanner = new Border
        {
            IsVisible = false,
            MaxWidth = 620,
            Margin = new Thickness(16),
            Padding = new Thickness(16, 12),
            CornerRadius = new CornerRadius(12),
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Top,
            Background = new SolidColorBrush(Color.FromArgb(242, 45, 14, 18)),
            BorderBrush = new SolidColorBrush(Color.Parse("#EF4444")),
            BorderThickness = new Thickness(1.5),
            Child = new StackPanel
            {
                Spacing = 6,
                Children = { _biosPromptTitle, _biosPromptDetails, biosActions }
            }
        };
        _stageHost.Children.Add(_biosPromptBanner);

        // Live RetroAchievements HUD Layer
        var raHudLayer = new Grid { IsHitTestVisible = false, Margin = new Thickness(14) };

        _raBannerTitle = new TextBlock { FontSize = 13, FontWeight = FontWeight.Black, Foreground = Brushes.White, HorizontalAlignment = HorizontalAlignment.Center };
        _raBannerSub = new TextBlock { FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = new SolidColorBrush(Color.Parse("#E2E8F0")), HorizontalAlignment = HorizontalAlignment.Center };
        _raBannerCard = new Border
        {
            IsVisible = false,
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Top,
            Padding = new Thickness(18, 9),
            CornerRadius = new CornerRadius(12),
            Background = new SolidColorBrush(Color.FromArgb(230, 11, 15, 25)),
            BorderThickness = new Thickness(1.5),
            Child = new StackPanel
            {
                Spacing = 2,
                Children = { _raBannerTitle, _raBannerSub }
            }
        };
        raHudLayer.Children.Add(_raBannerCard);

        _raToastBadge = new TextBlock { FontSize = 10, FontWeight = FontWeight.Black };
        _raToastTitle = new TextBlock { FontSize = 12.5, FontWeight = FontWeight.Bold, Foreground = Brushes.White, TextWrapping = TextWrapping.Wrap };
        _raToastDesc = new TextBlock { FontSize = 11, Foreground = new SolidColorBrush(Color.Parse("#CBD5E1")), TextWrapping = TextWrapping.Wrap };
        _raToastCard = new Border
        {
            IsVisible = false,
            MaxWidth = 340,
            HorizontalAlignment = HorizontalAlignment.Right,
            VerticalAlignment = VerticalAlignment.Top,
            Padding = new Thickness(14, 10),
            CornerRadius = new CornerRadius(12),
            Background = new SolidColorBrush(Color.FromArgb(236, 15, 23, 42)),
            BorderBrush = new SolidColorBrush(Color.Parse("#FACC15")),
            BorderThickness = new Thickness(1.5),
            Child = new StackPanel
            {
                Spacing = 3,
                Children =
                {
                    new StackPanel
                    {
                        Orientation = Orientation.Horizontal,
                        Spacing = 6,
                        Children =
                        {
                            new AuroraVectorIcon { Kind = AuroraIconKind.TrophyCrown, Size = 15, VerticalAlignment = VerticalAlignment.Center },
                            _raToastBadge
                        }
                    },
                    _raToastTitle,
                    _raToastDesc
                }
            }
        };
        raHudLayer.Children.Add(_raToastCard);

        var statusBottomStack = new StackPanel
        {
            Spacing = 6,
            HorizontalAlignment = HorizontalAlignment.Left,
            VerticalAlignment = VerticalAlignment.Bottom
        };

        _raChallengeText = new TextBlock { FontSize = 11, FontWeight = FontWeight.Bold, Foreground = new SolidColorBrush(Color.Parse("#FDE047")) };
        _raChallengePill = new Border
        {
            IsVisible = false,
            Padding = new Thickness(10, 5),
            CornerRadius = new CornerRadius(8),
            Background = new SolidColorBrush(Color.FromArgb(220, 30, 27, 15)),
            BorderBrush = new SolidColorBrush(Color.Parse("#FACC15")),
            BorderThickness = new Thickness(1),
            Child = _raChallengeText
        };
        statusBottomStack.Children.Add(_raChallengePill);

        _raMeasuredText = new TextBlock { FontSize = 11, FontWeight = FontWeight.SemiBold, Foreground = new SolidColorBrush(Color.Parse("#BAE6FD")) };
        _raMeasuredPill = new Border
        {
            IsVisible = false,
            Padding = new Thickness(10, 5),
            CornerRadius = new CornerRadius(8),
            Background = new SolidColorBrush(Color.FromArgb(220, 12, 24, 38)),
            BorderBrush = new SolidColorBrush(Color.Parse("#38BDF8")),
            BorderThickness = new Thickness(1),
            Child = _raMeasuredText
        };
        statusBottomStack.Children.Add(_raMeasuredPill);

        _raLeaderboardText = new TextBlock { FontSize = 11, FontWeight = FontWeight.SemiBold, Foreground = new SolidColorBrush(Color.Parse("#DDD6FE")) };
        _raLeaderboardPill = new Border
        {
            IsVisible = false,
            Padding = new Thickness(10, 5),
            CornerRadius = new CornerRadius(8),
            Background = new SolidColorBrush(Color.FromArgb(220, 24, 16, 42)),
            BorderBrush = new SolidColorBrush(Color.Parse("#A855F7")),
            BorderThickness = new Thickness(1),
            Child = _raLeaderboardText
        };
        statusBottomStack.Children.Add(_raLeaderboardPill);

        raHudLayer.Children.Add(statusBottomStack);
        _stageHost.Children.Add(raHudLayer);

        _raBannerTimer = new DispatcherTimer { Interval = TimeSpan.FromSeconds(4) };
        _raBannerTimer.Tick += (_, _) => { _raBannerTimer.Stop(); _raBannerCard.IsVisible = false; };

        _raToastTimer = new DispatcherTimer { Interval = TimeSpan.FromSeconds(4.5) };
        _raToastTimer.Tick += (_, _) => { _raToastTimer.Stop(); _raToastCard.IsVisible = false; };

        _raMeasuredTimer = new DispatcherTimer { Interval = TimeSpan.FromSeconds(4) };
        _raMeasuredTimer.Tick += (_, _) => { _raMeasuredTimer.Stop(); _raMeasuredPill.IsVisible = false; };

        _raLeaderboardTimer = new DispatcherTimer { Interval = TimeSpan.FromSeconds(4) };
        _raLeaderboardTimer.Tick += (_, _) => { _raLeaderboardTimer.Stop(); _raLeaderboardPill.IsVisible = false; };

        _stageHost.PropertyChanged += (_, ch) =>
        {
            if (ch.Property == BoundsProperty) InvalidateStageVisuals(force: true);
        };
        Children.Add(_stageHost);
        Grid.SetRow(_stageHost, 1);

        // 3D Boot Splash
        _bootSplash = new Grafx3DBootOverlay();
        Children.Add(_bootSplash);
        Grid.SetRowSpan(_bootSplash, 2);

        // Pause Overlay
        _pauseOverlay = new EmulationPauseOverlay { IsVisible = false };
        _pauseOverlay.ResumeRequested += () => SetPauseOverlay(false);
        _pauseOverlay.StopRequested += () => StormGrafxUiState.Instance.StopEmulation();
        _pauseOverlay.SaveSlotRequested += PerformQuickSave;
        _pauseOverlay.LoadSlotRequested += PerformQuickLoad;
        _pauseOverlay.RewindRequested += PerformRewind;
        _pauseOverlay.ResetRequested += () =>
        {
            StormGrafxUiState.Instance.Emulator.Reset();
            SetPauseOverlay(false);
        };
        Children.Add(_pauseOverlay);
        Grid.SetRowSpan(_pauseOverlay, 2);

        _speedRadialWheel = new StormSpeedRadialWheelOverlay();
        _stageHost.Children.Add(_speedRadialWheel);

        _ffHudGesture = CreateFastForwardGestureHandler(() => GetHudAnchorPoint(_ffBtn));
        _rwHudGesture = CreateRewindGestureHandler(() => GetHudAnchorPoint(_rwBtn));
        _ffOverlayGesture = CreateFastForwardGestureHandler(() => _lastQuickActionAnchor);
        _rwOverlayGesture = CreateRewindGestureHandler(() => _lastQuickActionAnchor);
        SpeedHotkeyGestureHandler.AttachToButton(_ffBtn, _ffHudGesture);
        SpeedHotkeyGestureHandler.AttachToButton(_rwBtn, _rwHudGesture);

        _uiTimer = new DispatcherTimer { Interval = TimeSpan.FromMilliseconds(16) };
        _uiTimer.Tick += OnUiTick;

        StormGrafxUiState.Instance.EmulationStarted += OnEmulationStarted;
        StormGrafxUiState.Instance.EmulationStopped += OnEmulationStopped;
        StormGrafxUiState.Instance.BiosMissingRequested += (plat, report) => Dispatcher.UIThread.Post(() => ShowBiosWarningBanner(plat, report));
        GrafxLoc.LanguageChanged += _ => Dispatcher.UIThread.Post(RefreshLocalization);
        StormGrafxUiState.Instance.SettingsSaved += () => Dispatcher.UIThread.Post(() =>
        {
            UpdateHardcoreHudButtons();
            UpdateKeyboardHudVisual();
            EnsureFrameGenLoop();
        });
        StormGrafxUiState.Instance.SkinOrOverlayChanged += () =>
        {
            InvalidateStageVisuals(force: true);
            EnsureFrameGenLoop();
        };
        StormGrafxUiState.Instance.FullscreenChanged += fs =>
        {
            _hudBar.IsVisible = !fs;
            InvalidateStageVisuals(force: true);
        };

        var emu = StormGrafxUiState.Instance.Emulator;
        emu.PauseRequested += () => Dispatcher.UIThread.Post(() =>
        {
            if (StormGrafxUiState.Instance.IsEmulationActive && !_pauseOverlay.IsVisible)
            {
                SetPauseOverlay(true);
            }
        });
        emu.PauseToggleRequested += () => Dispatcher.UIThread.Post(() =>
        {
            if (StormGrafxUiState.Instance.IsEmulationActive)
            {
                TogglePauseMenu();
            }
        });
        emu.ToggleKeyboardRequested += () => Dispatcher.UIThread.Post(() =>
        {
            if (StormGrafxUiState.Instance.IsEmulationActive && !_pauseOverlay.IsVisible)
            {
                ToggleNecKeyboardMode();
            }
        });
        emu.SwapMediaRequested += () => Dispatcher.UIThread.Post(() =>
        {
            if (StormGrafxUiState.Instance.IsEmulationActive && !_pauseOverlay.IsVisible)
            {
                _ = PickAndSwapMediaAsync(0);
            }
        });
        emu.RaSessionActivated += (session, hardcore) => Dispatcher.UIThread.Post(() =>
        {
            UpdateHardcoreHudButtons();
            ShowStartupBanner(session, hardcore);
        });
        emu.RaAchievementUnlocked += (ach, hardcore) => Dispatcher.UIThread.Post(() => ShowUnlockToast(ach, hardcore));
        emu.RaChallengePrimedChanged += (_, title, isPrimed) => Dispatcher.UIThread.Post(() => UpdateChallengePill(title, isPrimed));
        emu.RaMeasuredProgressUpdated += (_, title, val, target, fmt) => Dispatcher.UIThread.Post(() => ShowMeasuredPill(title, val, target, fmt));
        emu.RaLeaderboardUpdated += (_, title, score, fmt, type) => Dispatcher.UIThread.Post(() => UpdateLeaderboardPill(title, score, fmt, type));

        KeyDown += OnViewKeyDown;
        KeyUp += OnViewKeyUp;
        LostFocus += (_, _) =>
        {
            StormGrafxUiState.Instance.Emulator.SetKeyboardRewindHold(false);
            _keyboardMask = 0;
            _pointerOverlayMask = 0;
            _pressedQuickAction = null;
            _lastMousePos = null;
            PushMasks();
        };
    }

    private void ShowBiosWarningBanner(StormPlatform platform, SystemBiosReport report)
    {
        _lastMissingBiosPlatform = platform;
        _biosPromptTitle.Text = GrafxLoc.Format("BiosMissingRequiredFmt", GrafxRomRecord.GetPlatformFullName(platform));
        string missingList = string.Join(", ", report.Entries.Where(e => e.Required && e.Status == BiosStatusKind.MissingRequired).Select(e => e.ExpectedFile));
        if (string.IsNullOrWhiteSpace(missingList)) missingList = string.Join(", ", report.ExpectedFiles);
        _biosPromptDetails.Text = string.IsNullOrWhiteSpace(missingList)
            ? report.Summary
            : $"{report.Summary} ({missingList})";
        _biosImportBtnText.Text = GrafxLoc.T("BiosImportBtn");
        _biosSettingsBtnText.Text = GrafxLoc.T("MenuSettings");
        _biosPromptBanner.IsVisible = true;
    }

    private async Task ImportBiosAndRetryAsync()
    {
        var top = TopLevel.GetTopLevel(this);
        if (top?.StorageProvider == null) return;
        var files = await top.StorageProvider.OpenFilePickerAsync(new FilePickerOpenOptions
        {
            Title = GrafxLoc.T("BiosImportBtn"),
            AllowMultiple = false
        });
        string? path = files.Count > 0 ? files[0].TryGetLocalPath() : null;
        if (string.IsNullOrWhiteSpace(path)) return;

        var s = StormGrafxUiState.Instance.Settings;
        var (ok, targetName, _, _) = BiosInspection.ImportBiosFile(path, s.BiosDirectoryPath);
        if (ok)
        {
            StormGrafxUiState.Instance.NotifyStatus($"{GrafxLoc.T("BiosTitle")}: {targetName}");
            var plat = _lastMissingBiosPlatform != StormPlatform.None
                ? _lastMissingBiosPlatform
                : (StormGrafxUiState.Instance.SelectedRom?.Platform ?? StormPlatform.TgCd);
            var report = BiosInspection.InspectSystem(plat, s.BiosDirectoryPath);
            if (report.IsReady)
            {
                _biosPromptBanner.IsVisible = false;
                if (StormGrafxUiState.Instance.SelectedRom != null && !StormGrafxUiState.Instance.IsEmulationActive)
                {
                    StormGrafxUiState.Instance.StartEmulation(StormGrafxUiState.Instance.SelectedRom);
                }
            }
            else
            {
                ShowBiosWarningBanner(plat, report);
            }
        }
    }

    private void OnEmulationStarted(GrafxRomRecord rom)
    {
        _biosPromptBanner.IsVisible = false;
        _pauseOverlay.IsVisible = false;
        _keyboardMask = 0;
        _pointerOverlayMask = 0;
        _pressedQuickAction = null;
        _lastKnownFastForward = false;
        _rightStickBadge.IsVisible = false;
        _cursorReticle.IsVisible = false;
        _lastMousePos = null;
        _necKeyboardOverride = rom.IsNecComputer;
        UpdateKeyboardHudVisual();
        UpdateFastForwardLabel();
        _raBannerCard.IsVisible = false;
        _raToastCard.IsVisible = false;
        _raChallengePill.IsVisible = false;
        _raMeasuredPill.IsVisible = false;
        _raLeaderboardPill.IsVisible = false;
        UpdateHardcoreHudButtons();
        InvalidateStageVisuals(force: true);
        if (StormGrafxUiState.Instance.Settings.Show3DBootSplash)
        {
            string coreName = StormGrafxUiState.Instance.Emulator.ActiveCoreName;
            if (string.IsNullOrWhiteSpace(coreName))
            {
                coreName = GetCoreLabelForPlatform(rom.Platform, StormGrafxUiState.Instance.Settings);
            }
            _bootSplash.PlayForPlatform(rom.Platform, coreName);
        }
        if (!_uiTimer.IsEnabled) _uiTimer.Start();
        EnsureFrameGenLoop();
        Focus();
    }

    private void OnEmulationStopped()
    {
        _fgLoopActive = false;
        _fgLoopScheduled = false;
        _uiTimer.Stop();
        _lcdViewport.ResetHistory();
        _raBannerTimer.Stop();
        _raToastTimer.Stop();
        _raMeasuredTimer.Stop();
        _raLeaderboardTimer.Stop();
        _raBannerCard.IsVisible = false;
        _raToastCard.IsVisible = false;
        _raChallengePill.IsVisible = false;
        _raMeasuredPill.IsVisible = false;
        _raLeaderboardPill.IsVisible = false;
        _bootSplash.Dismiss();
        _pauseOverlay.IsVisible = false;
        _pressedQuickAction = null;
        _rightStickBadge.IsVisible = false;
        _cursorReticle.IsVisible = false;
        _lastMousePos = null;
    }

    private void RefreshLocalization()
    {
        ToolTip.SetTip(_skinBtn, GrafxLoc.T("HudSkinBtn"));
        if (!StormGrafxUiState.Instance.IsEmulationActive)
        {
            _skinLabel.Text = GrafxLoc.T("HudSkinBtn");
        }
        else
        {
            var plat = GetActiveOrFallbackPlatform();
            var settings = StormGrafxUiState.Instance.Settings;
            string bezelKey = settings.GetEffectiveImageBezelForPlatform(plat);
            if (!string.IsNullOrEmpty(bezelKey))
            {
                _skinLabel.Text = BezelCatalogService.Instance.FindBezel(bezelKey)?.Title ?? bezelKey;
            }
            else
            {
                var skin = settings.GetEffectiveSkinForPlatform(plat);
                _skinLabel.Text = GrafxConsoleSkinRenderer.GetLocalizedSkinName(skin);
            }
        }

        _ovLabel.Text = GrafxLoc.T("HudOverlayBtn");
        ToolTip.SetTip(_ovBtn, _ovLabel.Text);
        _mediaLabel.Text = GrafxLoc.T("MediaSwapTitle");
        ToolTip.SetTip(_mediaBtn, _mediaLabel.Text);
        _kbLabel.Text = GrafxLoc.T("KeyToggleKbLabel");
        ToolTip.SetTip(_kbBtn, _kbLabel.Text);
        _rwLabel.Text = GrafxLoc.T("HudRewindBtn");
        UpdateFastForwardLabel();
        _fsLabel.Text = GrafxLoc.T("HudFullscreenBtn");
        ToolTip.SetTip(_fsBtn, _fsLabel.Text);
        _svLabel.Text = GrafxLoc.T("HudSaveStateBtn");
        ToolTip.SetTip(_svBtn, _svLabel.Text);
        _ldLabel.Text = GrafxLoc.T("HudLoadStateBtn");
        _ssLabel.Text = GrafxLoc.T("HudScreenshotBtn");
        ToolTip.SetTip(_ssBtn, _ssLabel.Text);
        _psLabel.Text = GrafxLoc.T("HudPauseBtn");
        ToolTip.SetTip(_psBtn, _psLabel.Text);
        _exLabel.Text = GrafxLoc.T("HudExitBtn");
        ToolTip.SetTip(_exBtn, _exLabel.Text);
        UpdateHardcoreHudButtons();
        UpdateKeyboardHudVisual();
    }

    private void UpdateFastForwardLabel()
    {
        var emu = StormGrafxUiState.Instance.Emulator;
        string txt = GrafxLoc.Format("HudFastForwardFmt", emu.IsFastForward ? emu.FastForwardMultiplier : 1.0f);
        _ffText.Text = txt;
        ToolTip.SetTip(_ffBtn, txt);
        Color ffAccent = Color.Parse("#F59E0B");
        _ffBtn.Background = new SolidColorBrush(emu.IsFastForward ? Color.FromArgb(145, ffAccent.R, ffAccent.G, ffAccent.B) : Color.FromArgb(40, ffAccent.R, ffAccent.G, ffAccent.B));
        _ffBtn.BorderBrush = new SolidColorBrush(emu.IsFastForward ? ffAccent : Color.FromArgb(100, ffAccent.R, ffAccent.G, ffAccent.B));

        Color rwAccent = Color.Parse("#38BDF8");
        _rwBtn.Background = new SolidColorBrush(emu.IsRewindActive ? Color.FromArgb(145, rwAccent.R, rwAccent.G, rwAccent.B) : Color.FromArgb(40, rwAccent.R, rwAccent.G, rwAccent.B));
        _rwBtn.BorderBrush = new SolidColorBrush(emu.IsRewindActive ? rwAccent : Color.FromArgb(100, rwAccent.R, rwAccent.G, rwAccent.B));
    }

    private void UpdateHardcoreHudButtons()
    {
        bool hc = StormGrafxUiState.Instance.Emulator.IsHardcoreMode;
        _rwBtn.IsEnabled = !hc;
        _rwBtn.Opacity = hc ? 0.42 : 1.0;
        ToolTip.SetTip(_rwBtn, hc ? GrafxLoc.T("CoreRewindHardcoreBlocked") : GrafxLoc.T("HudRewindBtn"));

        _ldBtn.IsEnabled = !hc;
        _ldBtn.Opacity = hc ? 0.42 : 1.0;
        ToolTip.SetTip(_ldBtn, hc ? GrafxLoc.T("CoreLoadHardcoreBlocked") : GrafxLoc.T("HudLoadStateBtn"));
    }

    private bool IsNecKeyboardActive()
    {
        var plat = GetActiveOrFallbackPlatform();
        bool isComputer = plat is StormPlatform.Pc6001 or StormPlatform.Pc6601
            or StormPlatform.Pc8001 or StormPlatform.Pc8801
            or StormPlatform.Pc9801 or StormPlatform.Pc9821;
        return StormGrafxUiState.Instance.Settings.NecKeyboardPassThrough && (_necKeyboardOverride || isComputer);
    }

    private void UpdateKeyboardHudVisual()
    {
        bool active = IsNecKeyboardActive();
        _kbBtn.Opacity = active ? 1.0 : 0.68;
        _kbBtn.BorderBrush = new SolidColorBrush(active ? Color.Parse("#10B981") : Color.FromArgb(90, 16, 185, 129));
    }

    private void ShowStartupBanner(RaGameSessionInfo session, bool hardcore)
    {
        Color accent = hardcore ? Color.Parse("#FACC15") : Color.Parse("#38BDF8");
        _raBannerCard.BorderBrush = new SolidColorBrush(accent);
        _raBannerTitle.Foreground = new SolidColorBrush(accent);
        _raBannerTitle.Text = hardcore ? GrafxLoc.T("RaBannerHardcore") : GrafxLoc.T("RaBannerCasual");
        _raBannerSub.Text = $"{session.GameTitle}  |  {session.UnlockedCount} / {session.TotalCount}";
        _raBannerCard.IsVisible = true;
        _raBannerTimer.Stop();
        _raBannerTimer.Start();
    }

    private void ShowUnlockToast(RaAchievementInfo ach, bool hardcore)
    {
        if (!StormGrafxUiState.Instance.Settings.RetroAchievementsNotifications) return;
        Color accent = hardcore ? Color.Parse("#FACC15") : Color.Parse("#38BDF8");
        _raToastCard.BorderBrush = new SolidColorBrush(accent);
        _raToastBadge.Foreground = new SolidColorBrush(accent);
        string modeTag = hardcore ? GrafxLoc.T("RaBadgeHardcore") : GrafxLoc.T("RaBadgeCasual");
        _raToastBadge.Text = GrafxLoc.Format("RaTrophyUnlockedFmt", modeTag, ach.Points);
        _raToastTitle.Text = ach.Title;
        _raToastDesc.Text = ach.Description;
        _raToastCard.IsVisible = true;
        _raToastTimer.Stop();
        _raToastTimer.Start();
        AuroraTactileFeedbackService.Instance.PlayAchievementChime();
    }

    private void UpdateChallengePill(string title, bool isPrimed)
    {
        if (!StormGrafxUiState.Instance.Settings.RetroAchievementsChallengeIndicators)
        {
            _raChallengePill.IsVisible = false;
            return;
        }
        var primed = StormGrafxUiState.Instance.Emulator.GetPrimedAchievementsSnapshot();
        if (primed.Count == 0 && !isPrimed)
        {
            _raChallengePill.IsVisible = false;
            return;
        }
        _raChallengeText.Text = primed.Count > 1
            ? GrafxLoc.Format("RaChallengeManyFmt", primed.Count, title)
            : GrafxLoc.Format("RaChallengeSingleFmt", title);
        _raChallengePill.IsVisible = true;
    }

    private void ShowMeasuredPill(string title, int val, int target, string fmt)
    {
        if (!StormGrafxUiState.Instance.Settings.RetroAchievementsProgressIndicators) return;
        string progress = !string.IsNullOrWhiteSpace(fmt) ? fmt : $"{val}/{target}";
        _raMeasuredText.Text = $"{title}: {progress}";
        _raMeasuredPill.IsVisible = true;
        _raMeasuredTimer.Stop();
        _raMeasuredTimer.Start();
    }

    private void UpdateLeaderboardPill(string title, int score, string fmt, StormRaEventType type)
    {
        if (!StormGrafxUiState.Instance.Settings.RetroAchievementsShowLeaderboardPopups) return;
        string valText = !string.IsNullOrWhiteSpace(fmt) ? fmt : score.ToString();
        _raLeaderboardText.Text = type switch
        {
            StormRaEventType.LboardStarted => GrafxLoc.Format("RaLbBannerFmt", title),
            StormRaEventType.LboardUpdated => $"{title}: {valText}",
            StormRaEventType.LboardTriggered => GrafxLoc.Format("RaLbSubmittedFmt", title, valText),
            StormRaEventType.LboardCanceled => GrafxLoc.Format("RaLbCanceledFmt", title),
            _ => $"{title}: {valText}",
        };
        _raLeaderboardPill.IsVisible = true;
        _raLeaderboardTimer.Stop();
        if (type is StormRaEventType.LboardTriggered or StormRaEventType.LboardCanceled)
        {
            _raLeaderboardTimer.Start();
        }
    }

    private void OnUiTick(object? sender, EventArgs e)
    {
        if (!StormGrafxUiState.Instance.IsEmulationActive || StormGrafxUiState.Instance.IsPaused) return;

        var emu = StormGrafxUiState.Instance.Emulator;
        emu.PollRaEvents();

        if (ShouldRunFgLoop())
        {
            EnsureFrameGenLoop();
        }
        else
        {
            _fgLoopActive = false;
        }

        if (!_fgLoopActive && !_fgLoopScheduled)
        {
            PushFrameToViewport();
        }

        if (emu.IsFastForward != _lastKnownFastForward || emu.IsRewindActive != _lastKnownRewind)
        {
            _lastKnownFastForward = emu.IsFastForward;
            _lastKnownRewind = emu.IsRewindActive;
            UpdateFastForwardLabel();
        }

        uint gpMask = emu.Gamepad.PollButtonMask(out _, out _);
        uint visualMask = _keyboardMask | _pointerOverlayMask | gpMask | emu.RightStickPadMask;
        float rx = emu.RightStickLastRx;
        float ry = emu.RightStickLastRy;
        var activeQa = BuildActiveQuickActions(emu, StormGrafxUiState.Instance.Settings);
        string qaSig = BuildQuickActionSignature(activeQa);
        bool stickDeltaChanged = MathF.Abs(rx - _lastOverlayRx) > 0.02f || MathF.Abs(ry - _lastOverlayRy) > 0.02f;

        if (visualMask != _lastOverlayMask || qaSig != _lastQuickActionSig || stickDeltaChanged)
        {
            _lastOverlayMask = visualMask;
            RefreshOverlayBitmapOnly(visualMask);
        }

        string rHud = emu.RightStickHudStatus;
        if (!string.IsNullOrEmpty(rHud))
        {
            _rightStickBadgeText.Text = $"R-STICK: {rHud}";
            _rightStickBadge.IsVisible = true;
        }
        else
        {
            _rightStickBadge.IsVisible = false;
        }

        if ((StormGrafxUiState.Instance.Settings.ShowTouchMouseCrosshair || emu.IsRightStickMouseRecentlyActive) && _lastViewportRect.Width > 4 && _lastViewportRect.Height > 4)
        {
            double cx = _lastViewportRect.X + Math.Clamp(emu.CursorX, 0f, 1f) * _lastViewportRect.Width;
            double cy = _lastViewportRect.Y + Math.Clamp(emu.CursorY, 0f, 1f) * _lastViewportRect.Height;
            Canvas.SetLeft(_cursorReticle, cx - 9);
            Canvas.SetTop(_cursorReticle, cy - 9);
            _cursorReticle.IsVisible = true;
        }
        else
        {
            _cursorReticle.IsVisible = false;
        }

        var metrics = StormGrafxUiState.Instance.LastMetrics;
        if (metrics.Width > 0)
        {
            var cStats = metrics.CompilerStats.compiled_blocks > 0 ? metrics.CompilerStats : emu.GetCompilerStats();
            string fgTxt = StormGrafxUiState.Instance.Settings.FrameGeneration ? " | FG 120" : string.Empty;
            string jitTxt = cStats.compiled_blocks > 0
                ? $" | STORM COMPILER:{cStats.compiled_blocks} ({cStats.fast_dispatch_hit_rate:P0})"
                : string.Empty;
            _statsText.IsVisible = StormGrafxUiState.Instance.Settings.ShowFpsOverlay;
            _statsText.Text = $"{metrics.MeasuredFps:0.0} FPS{fgTxt} | {metrics.ActiveCore} ({metrics.Width}x{metrics.Height}){jitTxt}";
        }
    }

    private static bool ShouldRunFgLoop()
    {
        var st = StormGrafxUiState.Instance;
        return st.Settings.FrameGeneration &&
               st.IsEmulationActive &&
               !st.IsPaused &&
               st.Emulator.IsRunning &&
               !st.Emulator.IsPaused;
    }

    private void EnsureFrameGenLoop()
    {
        if (!ShouldRunFgLoop())
        {
            _fgLoopActive = false;
            return;
        }

        if (_fgLoopScheduled) return;
        if (TopLevel.GetTopLevel(this) == null) return;

        _fgLoopActive = true;
        ScheduleNextFgFrame();
    }

    private void ScheduleNextFgFrame()
    {
        if (_fgLoopScheduled) return;
        if (!ShouldRunFgLoop())
        {
            _fgLoopActive = false;
            return;
        }

        var top = TopLevel.GetTopLevel(this);
        if (top == null)
        {
            _fgLoopActive = false;
            return;
        }

        _fgLoopScheduled = true;
        top.RequestAnimationFrame(_ =>
        {
            _fgLoopScheduled = false;
            if (!ShouldRunFgLoop())
            {
                _fgLoopActive = false;
                return;
            }

            _fgLoopActive = true;
            PushFrameToViewport();
            ScheduleNextFgFrame();
        });
    }

    private void PushFrameToViewport()
    {
        var emu = StormGrafxUiState.Instance.Emulator;
        var settings = StormGrafxUiState.Instance.Settings;
        var plat = GetActiveOrFallbackPlatform();
        var prof = settings.GetOverlayProfileForPlatform(plat);
        var effectiveFilter = settings.VideoFilter;

        _lcdViewport.UpdateFromSession(
            emu,
            effectiveFilter,
            settings.FsrSharpness,
            settings.FsrQualityMode,
            settings.FrameGeneration,
            settings.Depth3dMode,
            settings.Depth3dStrength,
            prof.RetroArchShaderPath,
            settings.CustomShaderPasses,
            settings.RetroArchShaderParams);

        if (_lcdViewport.SourceWidth > 0 && _lcdViewport.SourceHeight > 0 &&
            (_lcdW != _lcdViewport.SourceWidth || _lcdH != _lcdViewport.SourceHeight))
        {
            _lcdW = _lcdViewport.SourceWidth;
            _lcdH = _lcdViewport.SourceHeight;
            InvalidateStageVisuals(force: true);
        }
    }

    protected override void OnDetachedFromVisualTree(VisualTreeAttachmentEventArgs e)
    {
        _fgLoopActive = false;
        _fgLoopScheduled = false;
        base.OnDetachedFromVisualTree(e);
    }

    private StormPlatform GetActiveOrFallbackPlatform()
    {
        var plat = StormGrafxUiState.Instance.Emulator.ActivePlatform;
        if (plat != StormPlatform.None) return plat;
        return StormGrafxUiState.Instance.SelectedRom?.Platform is { } p && p != StormPlatform.None
            ? p
            : StormPlatform.Tg16;
    }

    private static (int W, int H) GetDefaultResolutionForPlatform(StormPlatform plat) => plat switch
    {
        StormPlatform.Pc9801 or StormPlatform.Pc9821 => (640, 400),
        StormPlatform.Pc8001 or StormPlatform.Pc8801 => (640, 200),
        StormPlatform.Pc6001 or StormPlatform.Pc6601 => (256, 192),
        StormPlatform.Pcfx => (256, 240),
        _ => (256, 224),
    };

    private static string GetCoreLabelForPlatform(StormPlatform plat, GrafxAppSettings s)
    {
        _ = plat;
        _ = s;
        return "STORM CORE";
    }

    private void InvalidateStageVisuals(bool force)
    {
        int w = (int)Math.Round(_stageHost.Bounds.Width);
        int h = (int)Math.Round(_stageHost.Bounds.Height);
        if (w < 64 || h < 64) return;

        var settings = StormGrafxUiState.Instance.Settings;
        var plat = GetActiveOrFallbackPlatform();

        var (defW, defH) = GetDefaultResolutionForPlatform(plat);
        int natW = _lcdW > 0 ? _lcdW : defW;
        int natH = _lcdH > 0 ? _lcdH : defH;

        var skin = settings.GetEffectiveSkinForPlatform(plat);
        string bezelKey = settings.GetEffectiveImageBezelForPlatform(plat);
        var palette = GrafxConsoleSkinRenderer.GetPalette(skin);
        _skinLabel.Text = !string.IsNullOrEmpty(bezelKey)
            ? (BezelCatalogService.Instance.FindBezel(bezelKey)?.Title ?? bezelKey)
            : GrafxConsoleSkinRenderer.GetLocalizedSkinName(skin);

        var vp = GrafxConsoleSkinRenderer.ComputeScreenViewport(w, h, natW, natH, plat, settings);
        _lastViewportRect = vp;
        var activeProf = settings.GetOverlayProfileForPlatform(plat);
        int rot = activeProf.ScreenRect?.RotationDeg ?? 0;
        bool rotSwap = rot == 90 || rot == 270;
        double imgW = rotSwap ? vp.Height : vp.Width;
        double imgH = rotSwap ? vp.Width : vp.Height;
        double imgX = vp.X + (vp.Width - imgW) * 0.5;
        double imgY = vp.Y + (vp.Height - imgH) * 0.5;

        _lcdViewport.Width = imgW;
        _lcdViewport.Height = imgH;
        _lcdViewport.Margin = new Thickness(imgX, imgY, 0, 0);
        _lcdViewport.RenderTransformOrigin = new RelativePoint(0.5, 0.5, RelativeUnit.Relative);
        _lcdViewport.RenderTransform = rot != 0 ? new RotateTransform(rot) : null;
        _lcdViewport.InvalidateVisual();

        bool hideSkin = (skin == NecConsoleSkin.None && string.IsNullOrEmpty(bezelKey))
            || GrafxConsoleSkinRenderer.ShouldHideSkinForScreen(plat, settings);
        _chassisImage.IsVisible = !hideSkin;
        if (hideSkin)
        {
            _chassisImage.Source = null;
            _lastSkinKey = string.Empty;
        }
        else
        {
            int dimPct = settings.GetSkinDimmingForPlatform(plat);
            bool nightDim = settings.SkinNightDimming || dimPct < 90;
            string skinKey = $"{w}x{h}|{plat}|{skin}|{bezelKey}|{dimPct}|{nightDim}|{hideSkin}|{vp.X},{vp.Y},{vp.Width},{vp.Height}";
            if (force || skinKey != _lastSkinKey || _lastSkinPlatform != plat)
            {
                _lastSkinKey = skinKey;
                _lastSkinPlatform = plat;
                _chassisImage.Source = GrafxConsoleSkinRenderer.RenderChassisBitmap(w, h, vp, plat, palette, nightDim, bezelKey, dimPct);
            }
        }

        var prof = settings.GetOverlayProfileForPlatform(plat);
        string ovKey = $"{w}x{h}|{plat}|{prof.OverlayLayout}|{prof.ButtonStyle}|{prof.Opacity:0.00}|{prof.Scale:0.00}|{prof.ShowControlsDeck}|{prof.ShowSixButtons}|{prof.ShowTurboSwitches}|{prof.SeparateFaceButtons}|{prof.ButtonSpacingPercent}|{prof.ShowQuickActionsBar}|{settings.ShowQuickActionsBar}|{vp.X},{vp.Y}";
        if (force || ovKey != _lastOverlayKey)
        {
            _lastOverlayKey = ovKey;
            _hitboxes = GrafxOverlayRenderer.ComputeHitboxes(w, h, prof);
            _quickActionHitboxes = (settings.ShowQuickActionsBar && prof.ShowQuickActionsBar)
                ? GrafxOverlayRenderer.ComputeQuickActionHitboxes(w, h, prof)
                : [];
            RefreshOverlayBitmapOnly(_lastOverlayMask == uint.MaxValue ? 0 : _lastOverlayMask);
        }
    }

    private void RefreshOverlayBitmapOnly(uint pressedMask)
    {
        int w = (int)Math.Round(_stageHost.Bounds.Width);
        int h = (int)Math.Round(_stageHost.Bounds.Height);
        if (w < 64 || h < 64) return;

        var settings = StormGrafxUiState.Instance.Settings;
        var emu = StormGrafxUiState.Instance.Emulator;
        var plat = GetActiveOrFallbackPlatform();
        var prof = settings.GetOverlayProfileForPlatform(plat);
        var vp = _lastViewportRect.Width > 0
            ? _lastViewportRect
            : new Rect(_lcdViewport.Margin.Left, _lcdViewport.Margin.Top, _lcdViewport.Width, _lcdViewport.Height);
        var activeQuickActions = BuildActiveQuickActions(emu, settings);
        float rx = emu.RightStickLastRx;
        float ry = emu.RightStickLastRy;
        _lastOverlayRx = rx;
        _lastOverlayRy = ry;
        _lastQuickActionSig = BuildQuickActionSignature(activeQuickActions);
        bool showTouch = settings.ShowTouchControls && !(settings.HideTouchOnGamepad && emu.Gamepad.IsConnected);
        _overlayImage.IsVisible = showTouch;
        _overlayImage.Source = GrafxOverlayRenderer.RenderOverlayBitmap(w, h, vp, plat, prof, pressedMask, activeQuickActions, rx, ry);
    }

    private HashSet<OverlayQuickAction> BuildActiveQuickActions(GrafxEmulatorSession emu, GrafxAppSettings settings)
    {
        var active = new HashSet<OverlayQuickAction>();
        if (emu.IsPaused || _pauseOverlay.IsVisible) active.Add(OverlayQuickAction.Pause);
        if (emu.IsFastForward) active.Add(OverlayQuickAction.FastForward);
        if (emu.IsRewindActive) active.Add(OverlayQuickAction.Rewind);
        if (settings.SixButtonPad) active.Add(OverlayQuickAction.SixButtonToggle);
        if (IsMouseForwardingEnabled()) active.Add(OverlayQuickAction.MouseToggle);
        if (IsNecKeyboardActive()) active.Add(OverlayQuickAction.KeyboardToggle);
        if (_pressedQuickAction is { } qa) active.Add(qa);
        return active;
    }

    private static string BuildQuickActionSignature(HashSet<OverlayQuickAction> actions)
    {
        uint bits = 0;
        foreach (var a in actions) bits |= 1u << ((int)a & 31);
        return bits.ToString("X");
    }

    private static Grid CreateMouseCursorReticle()
    {
        var g = new Grid { Width = 18, Height = 18, IsHitTestVisible = false };
        g.Children.Add(new Ellipse
        {
            Width = 14,
            Height = 14,
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Center,
            Stroke = new SolidColorBrush(Color.Parse("#38BDF8")),
            StrokeThickness = 1.6,
            Fill = new SolidColorBrush(Color.FromArgb(40, 56, 189, 248))
        });
        g.Children.Add(new Ellipse
        {
            Width = 3.5,
            Height = 3.5,
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Center,
            Fill = Brushes.White
        });
        var tickBrush = new SolidColorBrush(Color.FromArgb(220, 255, 255, 255));
        g.Children.Add(new Line { StartPoint = new Point(9, 0), EndPoint = new Point(9, 4), Stroke = tickBrush, StrokeThickness = 1.3 });
        g.Children.Add(new Line { StartPoint = new Point(9, 14), EndPoint = new Point(9, 18), Stroke = tickBrush, StrokeThickness = 1.3 });
        g.Children.Add(new Line { StartPoint = new Point(0, 9), EndPoint = new Point(4, 9), Stroke = tickBrush, StrokeThickness = 1.3 });
        g.Children.Add(new Line { StartPoint = new Point(14, 9), EndPoint = new Point(18, 9), Stroke = tickBrush, StrokeThickness = 1.3 });
        return g;
    }

    private bool IsMouseForwardingEnabled()
    {
        var emu = StormGrafxUiState.Instance.Emulator;
        if (!emu.IsRunning || emu.IsPaused || !StormGrafxUiState.Instance.Settings.MouseCaptureEnabled) return false;
        return emu.ActivePlatform is StormPlatform.Pcfx or StormPlatform.Pc8801 or StormPlatform.Pc9801 or StormPlatform.Pc9821
            || emu.ActiveHardwareFlags.HasFlag(StormHwFlags.Mouse);
    }

    private static uint GetMouseButtonsMask(PointerPointProperties props)
    {
        uint m = 0;
        if (props.IsLeftButtonPressed) m |= 1u;
        if (props.IsRightButtonPressed) m |= 2u;
        if (props.IsMiddleButtonPressed) m |= 4u;
        return m;
    }

    private void OnOverlayPointerPressed(object? sender, PointerPressedEventArgs e)
    {
        Focus();
        var pt = e.GetCurrentPoint(_overlayImage);
        foreach (var qa in _quickActionHitboxes)
        {
            if (qa.Bounds.Contains(pt.Position))
            {
                _pressedQuickAction = qa.Action;
                _lastQuickActionAnchor = qa.Bounds.Center;
                e.Pointer.Capture(_overlayImage);
                if (qa.Action is OverlayQuickAction.FastForward or OverlayQuickAction.Rewind)
                {
                    var handler = qa.Action == OverlayQuickAction.FastForward ? _ffOverlayGesture : _rwOverlayGesture;
                    StopOverlayHoldTimer();
                    if (handler.OnPressDown(Environment.TickCount64))
                    {
                        _overlayHoldTimer = new DispatcherTimer
                        {
                            Interval = TimeSpan.FromMilliseconds(SpeedHotkeyGestureHandler.HoldThresholdMs)
                        };
                        _overlayHoldTimer.Tick += (_, _) =>
                        {
                            StopOverlayHoldTimer();
                            handler.OnHoldTimerFired(Environment.TickCount64);
                        };
                        _overlayHoldTimer.Start();
                    }
                }
                RefreshOverlayBitmapOnly(_lastOverlayMask == uint.MaxValue ? 0 : _lastOverlayMask);
                e.Handled = true;
                return;
            }
        }
        bool hitButton = _hitboxes.Any(hb => hb.Bounds.Contains(pt.Position));
        if (hitButton)
        {
            _isPointerDownOnOverlay = true;
            e.Pointer.Capture(_overlayImage);
            UpdatePointerHit(pt.Position);
        }
        else if (IsMouseForwardingEnabled())
        {
            _lastMousePos = pt.Position;
            StormGrafxUiState.Instance.Emulator.SendMouse(0, 0, GetMouseButtonsMask(pt.Properties));
        }
    }

    private void OnOverlayPointerMoved(object? sender, PointerEventArgs e)
    {
        if (_pressedQuickAction.HasValue)
        {
            return;
        }
        var pt = e.GetCurrentPoint(_overlayImage);
        if (_isPointerDownOnOverlay)
        {
            UpdatePointerHit(pt.Position);
            return;
        }

        if (IsMouseForwardingEnabled())
        {
            if (_lastMousePos.HasValue)
            {
                double vw = Math.Max(1.0, _lastViewportRect.Width);
                double vh = Math.Max(1.0, _lastViewportRect.Height);
                var m = StormGrafxUiState.Instance.LastMetrics;
                double refW = Math.Max(256.0, m.Width);
                double refH = Math.Max(200.0, m.Height);
                int dx = (int)Math.Round((pt.Position.X - _lastMousePos.Value.X) * (refW / vw));
                int dy = (int)Math.Round((pt.Position.Y - _lastMousePos.Value.Y) * (refH / vh));
                if (dx != 0 || dy != 0)
                {
                    StormGrafxUiState.Instance.Emulator.SendMouse(dx, dy, GetMouseButtonsMask(pt.Properties));
                }
            }
            _lastMousePos = pt.Position;
        }
    }

    private void OnOverlayPointerReleased(object? sender, PointerReleasedEventArgs e)
    {
        if (e.Pointer.Captured == _overlayImage)
        {
            e.Pointer.Capture(null);
        }
        if (_pressedQuickAction is { } qa)
        {
            _pressedQuickAction = null;
            if (qa is OverlayQuickAction.FastForward or OverlayQuickAction.Rewind)
            {
                StopOverlayHoldTimer();
                var handler = qa == OverlayQuickAction.FastForward ? _ffOverlayGesture : _rwOverlayGesture;
                handler.OnRelease(Environment.TickCount64);
                UpdateFastForwardLabel();
                RefreshOverlayBitmapOnly(_lastOverlayMask == uint.MaxValue ? 0 : _lastOverlayMask);
                e.Handled = true;
                return;
            }
            var pt = e.GetCurrentPoint(_overlayImage);
            bool inside = _quickActionHitboxes.Any(box => box.Action == qa && box.Bounds.Contains(pt.Position));
            if (inside)
            {
                AuroraTactileFeedbackService.Instance.PlayClick();
                ExecuteQuickAction(qa);
            }
            RefreshOverlayBitmapOnly(_lastOverlayMask == uint.MaxValue ? 0 : _lastOverlayMask);
            e.Handled = true;
            return;
        }
        if (_isPointerDownOnOverlay)
        {
            ReleaseOverlayButtons();
        }
        else if (IsMouseForwardingEnabled())
        {
            var pt = e.GetCurrentPoint(_overlayImage);
            StormGrafxUiState.Instance.Emulator.SendMouse(0, 0, GetMouseButtonsMask(pt.Properties));
        }
    }

    private void ExecuteQuickAction(OverlayQuickAction action)
    {
        switch (action)
        {
            case OverlayQuickAction.Pause:
                TogglePauseMenu();
                break;
            case OverlayQuickAction.FastForward:
                ToggleFastForward();
                break;
            case OverlayQuickAction.Rewind:
                PerformRewind();
                break;
            case OverlayQuickAction.QuickSave:
                PerformQuickSave(_activeSlot);
                break;
            case OverlayQuickAction.QuickLoad:
                PerformQuickLoad(_activeSlot);
                break;
            case OverlayQuickAction.Screenshot:
                TakeScreenshot();
                break;
            case OverlayQuickAction.SixButtonToggle:
            {
                var s = StormGrafxUiState.Instance.Settings;
                s.SixButtonPad = !s.SixButtonPad;
                var plat = GetActiveOrFallbackPlatform();
                s.GetOverlayProfileForPlatform(plat).ShowSixButtons = s.SixButtonPad;
                StormGrafxUiState.Instance.SaveSettings(notify: true);
                InvalidateStageVisuals(force: true);
                break;
            }
            case OverlayQuickAction.MouseToggle:
            {
                var s = StormGrafxUiState.Instance.Settings;
                s.MouseCaptureEnabled = !s.MouseCaptureEnabled;
                StormGrafxUiState.Instance.SaveSettings(notify: true);
                RefreshOverlayBitmapOnly(_lastOverlayMask == uint.MaxValue ? 0 : _lastOverlayMask);
                break;
            }
            case OverlayQuickAction.KeyboardToggle:
                ToggleNecKeyboardMode();
                break;
            case OverlayQuickAction.DiscSwap:
                _ = PickAndSwapMediaAsync(0);
                break;
        }
    }

    private void ReleaseOverlayButtons()
    {
        StopOverlayHoldTimer();
        if (_pressedQuickAction == OverlayQuickAction.FastForward) _ffOverlayGesture.OnCancel();
        if (_pressedQuickAction == OverlayQuickAction.Rewind) _rwOverlayGesture.OnCancel();
        _isPointerDownOnOverlay = false;
        _pressedQuickAction = null;
        _pointerOverlayMask = 0;
        PushMasks();
    }

    private void UpdatePointerHit(Point p)
    {
        uint mask = 0;
        foreach (var hb in _hitboxes)
        {
            if (hb.Bounds.Contains(p)) mask |= (uint)hb.Key;
        }
        if (mask != _pointerOverlayMask)
        {
            _pointerOverlayMask = mask;
            PushMasks();
        }
    }

    private void PushMasks()
    {
        StormGrafxUiState.Instance.Emulator.SetKeyboardMask(_keyboardMask);
        StormGrafxUiState.Instance.Emulator.SetOverlayMask(_pointerOverlayMask);
    }

    private void OnViewKeyDown(object? sender, KeyEventArgs e)
    {
        var curCfg = StormGrafxUiState.Instance.Settings;
        if ((e.Key == Key.Escape && !IsNecKeyboardActive()) || MatchesBinding(e.Key, curCfg.KeyBindings, "OpenMenu"))
        {
            TogglePauseMenu();
            e.Handled = true;
            return;
        }
        if (e.Key == Key.Escape && e.KeyModifiers.HasFlag(KeyModifiers.Shift))
        {
            TogglePauseMenu();
            e.Handled = true;
            return;
        }
        if (_pauseOverlay.IsVisible || e.Source is TextBox || TopLevel.GetTopLevel(this)?.FocusManager?.GetFocusedElement() is TextBox)
        {
            return;
        }

        var settings = StormGrafxUiState.Instance.Settings;
        if (e.Key == Key.F3 && !IsNecKeyboardActive())
        {
            settings.ShowFpsOverlay = !settings.ShowFpsOverlay;
            _statsText.IsVisible = settings.ShowFpsOverlay;
            StormGrafxUiState.Instance.SaveSettings();
            StormGrafxUiState.Instance.NotifyStatus(GrafxLoc.T(settings.ShowFpsOverlay ? "HudFpsOverlayOn" : "HudFpsOverlayOff"));
            e.Handled = true;
            return;
        }
        if (MatchesBindingOrDefault(e.Key, settings.KeyBindings, "QuickSave", Key.F5))
        {
            PerformQuickSave(_activeSlot);
            e.Handled = true;
            return;
        }
        if (MatchesBindingOrDefault(e.Key, settings.KeyBindings, "QuickLoad", Key.F8))
        {
            PerformQuickLoad(_activeSlot);
            e.Handled = true;
            return;
        }
        if (MatchesBindingOrDefault(e.Key, settings.KeyBindings, "SwapMedia", Key.F9))
        {
            _ = PickAndSwapMediaAsync(0);
            e.Handled = true;
            return;
        }
        if (MatchesBindingOrDefault(e.Key, settings.KeyBindings, "ToggleKeyboard", Key.F12))
        {
            if (e.KeyModifiers.HasFlag(KeyModifiers.Control))
            {
                TakeScreenshot();
            }
            else
            {
                ToggleNecKeyboardMode();
            }
            e.Handled = true;
            return;
        }
        if (e.Key == Key.PrintScreen)
        {
            TakeScreenshot();
            e.Handled = true;
            return;
        }

        if (IsNecKeyboardActive() && TrySendNecKeyboardEvent(e, pressed: true))
        {
            e.Handled = true;
            return;
        }

        if (MatchesBinding(e.Key, settings.KeyBindings, "HoldFastForward"))
        {
            var emu = StormGrafxUiState.Instance.Emulator;
            if (!emu.IsFastForward)
            {
                emu.SetFastForward(true, settings.FastForwardMultiplier);
                UpdateFastForwardLabel();
            }
            e.Handled = true;
            return;
        }
        if (MatchesBinding(e.Key, settings.KeyBindings, "FastForward"))
        {
            var emu = StormGrafxUiState.Instance.Emulator;
            bool toggleMode = string.Equals(settings.FastForwardMode, "toggle", StringComparison.OrdinalIgnoreCase);
            bool next = toggleMode ? !emu.IsFastForward : true;
            if (emu.IsFastForward != next)
            {
                emu.SetFastForward(next, next ? settings.FastForwardMultiplier : 1.0f);
                UpdateFastForwardLabel();
            }
            e.Handled = true;
            return;
        }
        if (MatchesBinding(e.Key, settings.KeyBindings, "Rewind"))
        {
            StormGrafxUiState.Instance.Emulator.SetKeyboardRewindHold(true);
            e.Handled = true;
            return;
        }

        uint bit = MapKeyToMask(e.Key, settings.KeyBindings);
        if (bit != 0)
        {
            _keyboardMask |= bit;
            PushMasks();
            e.Handled = true;
        }
    }

    private void OnViewKeyUp(object? sender, KeyEventArgs e)
    {
        if (_pauseOverlay.IsVisible || e.Source is TextBox || TopLevel.GetTopLevel(this)?.FocusManager?.GetFocusedElement() is TextBox)
        {
            return;
        }

        if (IsNecKeyboardActive() && TrySendNecKeyboardEvent(e, pressed: false))
        {
            e.Handled = true;
            return;
        }

        var settings = StormGrafxUiState.Instance.Settings;
        if (MatchesBinding(e.Key, settings.KeyBindings, "Rewind"))
        {
            StormGrafxUiState.Instance.Emulator.SetKeyboardRewindHold(false);
            e.Handled = true;
            return;
        }
        if (MatchesBinding(e.Key, settings.KeyBindings, "HoldFastForward") ||
            (MatchesBinding(e.Key, settings.KeyBindings, "FastForward") && !string.Equals(settings.FastForwardMode, "toggle", StringComparison.OrdinalIgnoreCase)))
        {
            StormGrafxUiState.Instance.Emulator.SetFastForward(false, 1.0f);
            UpdateFastForwardLabel();
            e.Handled = true;
            return;
        }

        uint bit = MapKeyToMask(e.Key, settings.KeyBindings);
        if (bit != 0)
        {
            _keyboardMask &= ~bit;
            PushMasks();
            e.Handled = true;
        }
    }

    private static bool TrySendNecKeyboardEvent(KeyEventArgs e, bool pressed)
    {
        var emu = StormGrafxUiState.Instance.Emulator;
        StormNecKey special = e.Key switch
        {
            Key.Escape => StormNecKey.Esc,
            Key.Return => StormNecKey.Return,
            Key.Space => StormNecKey.Space,
            Key.Back => StormNecKey.Backspace,
            Key.Tab => StormNecKey.Tab,
            Key.LeftShift or Key.RightShift => StormNecKey.Shift,
            Key.LeftCtrl or Key.RightCtrl => StormNecKey.Ctrl,
            Key.LeftAlt or Key.RightAlt => StormNecKey.Graph,
            Key.Pause => StormNecKey.Stop,
            Key.Insert => StormNecKey.Help,
            Key.KanaMode => StormNecKey.Kana,
            Key.Up => StormNecKey.Up,
            Key.Down => StormNecKey.Down,
            Key.Left => StormNecKey.Left,
            Key.Right => StormNecKey.Right,
            Key.F1 => StormNecKey.F1,
            Key.F2 => StormNecKey.F2,
            Key.F3 => StormNecKey.F3,
            Key.F4 => StormNecKey.F4,
            Key.F5 => StormNecKey.F5,
            Key.F6 => StormNecKey.F6,
            Key.F7 => StormNecKey.F7,
            Key.F8 => StormNecKey.F8,
            Key.F9 => StormNecKey.F9,
            Key.F10 => StormNecKey.F10,
            _ => StormNecKey.None,
        };
        if (special != StormNecKey.None)
        {
            emu.SendNecKey(special, pressed);
            return true;
        }

        if (e.Key >= Key.A && e.Key <= Key.Z)
        {
            bool shift = e.KeyModifiers.HasFlag(KeyModifiers.Shift);
            char ch = (char)((shift ? 'A' : 'a') + (e.Key - Key.A));
            emu.SendNecAsciiChar(ch, pressed);
            return true;
        }
        if (e.Key >= Key.D0 && e.Key <= Key.D9)
        {
            char ch = (char)('0' + (e.Key - Key.D0));
            emu.SendNecAsciiChar(ch, pressed);
            return true;
        }
        if (e.Key >= Key.NumPad0 && e.Key <= Key.NumPad9)
        {
            char ch = (char)('0' + (e.Key - Key.NumPad0));
            emu.SendNecAsciiChar(ch, pressed);
            return true;
        }
        char punct = e.Key switch
        {
            Key.OemMinus => '-',
            Key.OemPlus => '=',
            Key.OemOpenBrackets => '[',
            Key.OemCloseBrackets => ']',
            Key.OemSemicolon => ';',
            Key.OemQuotes => '\'',
            Key.OemComma => ',',
            Key.OemPeriod => '.',
            Key.OemQuestion => '/',
            Key.OemPipe => '\\',
            _ => '\0',
        };
        if (punct != '\0')
        {
            emu.SendNecAsciiChar(punct, pressed);
            return true;
        }
        return false;
    }

    private static bool MatchesBinding(Key key, Dictionary<string, string> map, string action)
    {
        return map.TryGetValue(action, out string? name) &&
               Enum.TryParse<Key>(name, true, out var parsed) &&
               parsed == key;
    }

    private static bool MatchesBindingOrDefault(Key key, Dictionary<string, string> map, string action, Key fallback)
    {
        if (map.TryGetValue(action, out string? name) && Enum.TryParse<Key>(name, true, out var parsed))
        {
            return parsed == key;
        }
        return key == fallback;
    }

    private static uint MapKeyToMask(Key key, Dictionary<string, string> map)
    {
        if (MatchesBinding(key, map, "Up")) return (uint)StormKeyMask.Up;
        if (MatchesBinding(key, map, "Down")) return (uint)StormKeyMask.Down;
        if (MatchesBinding(key, map, "Left")) return (uint)StormKeyMask.Left;
        if (MatchesBinding(key, map, "Right")) return (uint)StormKeyMask.Right;
        if (MatchesBinding(key, map, "ButtonI")) return (uint)StormKeyMask.ButtonI;
        if (MatchesBinding(key, map, "ButtonII")) return (uint)StormKeyMask.ButtonII;
        if (MatchesBinding(key, map, "ButtonIII")) return (uint)StormKeyMask.ButtonIII;
        if (MatchesBinding(key, map, "ButtonIV")) return (uint)StormKeyMask.ButtonIV;
        if (MatchesBinding(key, map, "ButtonV")) return (uint)StormKeyMask.ButtonV;
        if (MatchesBinding(key, map, "ButtonVI")) return (uint)StormKeyMask.ButtonVI;
        if (MatchesBinding(key, map, "Run")) return (uint)StormKeyMask.Run;
        if (MatchesBinding(key, map, "Select")) return (uint)StormKeyMask.Select;
        if (MatchesBinding(key, map, "TurboI")) return (uint)StormKeyMask.TurboI;
        if (MatchesBinding(key, map, "TurboII")) return (uint)StormKeyMask.TurboII;
        return 0;
    }

    private void CyclePlatformSkin()
    {
        var s = StormGrafxUiState.Instance.Settings;
        var plat = GetActiveOrFallbackPlatform();
        var skins = GrafxAppSettings.GetSkinsForPlatform(plat);
        var current = s.GetEffectiveSkinForPlatform(plat);
        int idx = -1;
        for (int i = 0; i < skins.Count; i++)
        {
            if (skins[i] == current) { idx = i; break; }
        }
        var next = skins[(idx + 1) % skins.Count];
        s.SetSkinForPlatform(plat, next);
        StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
        Focus();
    }

    private void ToggleControlsDeck()
    {
        var plat = GetActiveOrFallbackPlatform();
        var prof = StormGrafxUiState.Instance.Settings.GetOverlayProfileForPlatform(plat);
        prof.ShowControlsDeck = !prof.ShowControlsDeck;
        StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
        Focus();
    }

    private void ToggleNecKeyboardMode()
    {
        _necKeyboardOverride = !_necKeyboardOverride;
        if (_necKeyboardOverride && !StormGrafxUiState.Instance.Settings.NecKeyboardPassThrough)
        {
            StormGrafxUiState.Instance.Settings.NecKeyboardPassThrough = true;
            StormGrafxUiState.Instance.SaveSettings();
        }
        UpdateKeyboardHudVisual();
        Focus();
    }

    private async Task PickAndSwapMediaAsync(int slot)
    {
        var top = TopLevel.GetTopLevel(this);
        if (top?.StorageProvider == null) return;
        var files = await top.StorageProvider.OpenFilePickerAsync(new FilePickerOpenOptions
        {
            Title = GrafxLoc.T("MediaSwapTitle"),
            AllowMultiple = false
        });
        string? path = files.Count > 0 ? files[0].TryGetLocalPath() : null;
        if (!string.IsNullOrWhiteSpace(path))
        {
            StormGrafxUiState.Instance.Emulator.SwapMedia(slot, path);
        }
        Focus();
    }

    private void ToggleFastForward()
    {
        var emu = StormGrafxUiState.Instance.Emulator;
        bool next = !emu.IsFastForward;
        float mult = StormGrafxUiState.Instance.Settings.FastForwardMultiplier;
        emu.SetFastForward(next, mult);
        UpdateFastForwardLabel();
        Focus();
    }

    private void TogglePauseMenu() => SetPauseOverlay(!_pauseOverlay.IsVisible);

    private void SetPauseOverlay(bool open)
    {
        _pauseOverlay.IsVisible = open;
        if (open)
        {
            StopOverlayHoldTimer();
            _speedRadialWheel.IsVisible = false;
            _keyboardMask = 0;
            _pointerOverlayMask = 0;
            _pressedQuickAction = null;
            _cursorReticle.IsVisible = false;
            _lastMousePos = null;
            PushMasks();
        }
        StormGrafxUiState.Instance.SetPaused(open);
        if (open)
        {
            _fgLoopActive = false;
            _pauseOverlay.RefreshOnOpen();
        }
        else
        {
            EnsureFrameGenLoop();
            Focus();
        }
    }

    private void PerformQuickSave(int slot)
    {
        _activeSlot = slot;
        var emu = StormGrafxUiState.Instance.Emulator;
        if (emu.SaveState(slot))
        {
            byte[] snap = [];
            emu.CopyCurrentFrameBgra(ref snap, out int w, out int h);
            if (snap.Length > 0)
            {
                string thumbPath = StormGrafxPaths.GetSaveStateThumbnailPath(emu.ActiveRomKey, slot);
                BitmapHelper.SaveBgraPng(snap, w, h, thumbPath);
            }
            AuroraTactileFeedbackService.Instance.PlayAchievementChime();
        }
    }

    private void PerformQuickLoad(int slot)
    {
        if (StormGrafxUiState.Instance.Emulator.IsHardcoreMode ||
            !StormGrafxUiState.Instance.RetroAchievements.IsFeatureAllowedInCurrentMode("loadstate"))
        {
            StormGrafxUiState.Instance.NotifyStatus(GrafxLoc.T("CoreLoadHardcoreBlocked"));
            return;
        }
        _activeSlot = slot;
        if (StormGrafxUiState.Instance.Emulator.LoadState(slot))
        {
            PushFrameToViewport();
            if (_pauseOverlay.IsVisible)
            {
                SetPauseOverlay(false);
            }
            AuroraTactileFeedbackService.Instance.PlayClick();
        }
    }

    private void PerformRewind()
    {
        if (StormGrafxUiState.Instance.Emulator.IsHardcoreMode ||
            !StormGrafxUiState.Instance.RetroAchievements.IsFeatureAllowedInCurrentMode("rewind"))
        {
            StormGrafxUiState.Instance.NotifyStatus(GrafxLoc.T("CoreRewindHardcoreBlocked"));
            return;
        }
        if (StormGrafxUiState.Instance.Emulator.RewindStep())
        {
            PushFrameToViewport();
            StormGrafxUiState.Instance.NotifyStatus(GrafxLoc.T("HudRewindDone"));
        }
    }

    private void TakeScreenshot()
    {
        try
        {
            byte[] snap = [];
            int bytes = StormGrafxUiState.Instance.Emulator.CopyCurrentFrameBgra(ref snap, out int w, out int h);
            if (bytes <= 0) return;
            string key = StormGrafxPaths.SanitizeFileKey(StormGrafxUiState.Instance.Emulator.ActiveRomKey);
            string file = System.IO.Path.Combine(StormGrafxPaths.ScreenshotsDirectory, $"{key}_{DateTime.Now:yyyyMMdd_HHmmss}.png");
            BitmapHelper.SaveBgraPng(snap, w, h, file);
            AuroraTactileFeedbackService.Instance.PlayAchievementChime();
            StormGrafxUiState.Instance.NotifyStatus(GrafxLoc.Format("HudScreenshotSavedFmt", System.IO.Path.GetFileName(file)));
        }
        catch (Exception ex)
        {
            StormGrafxUiState.Instance.NotifyStatus(GrafxLoc.Format("HudScreenshotErrFmt", ex.Message));
        }
    }

    private void StopOverlayHoldTimer()
    {
        if (_overlayHoldTimer != null)
        {
            _overlayHoldTimer.Stop();
            _overlayHoldTimer = null;
        }
    }

    private Point GetHudAnchorPoint(Control btn)
    {
        double w = _stageHost.Bounds.Width > 0 ? _stageHost.Bounds.Width : 900.0;
        double x = Math.Clamp(btn.Bounds.Center.X, 140.0, Math.Max(140.0, w - 140.0));
        return new Point(x, 140.0);
    }

    private SpeedHotkeyGestureHandler CreateFastForwardGestureHandler(Func<Point> getAnchor) => new(
        isActive: () => StormGrafxUiState.Instance.Emulator.IsFastForward,
        onSetActive: active =>
        {
            var emu = StormGrafxUiState.Instance.Emulator;
            float mult = StormGrafxUiState.Instance.Settings.FastForwardMultiplier;
            emu.SetFastForward(active, active ? mult : 1.0f);
            UpdateFastForwardLabel();
        },
        onOpenSpeedWheel: () =>
        {
            var s = StormGrafxUiState.Instance.Settings;
            var emu = StormGrafxUiState.Instance.Emulator;
            _speedRadialWheel.Show(
                isRewind: false,
                anchor: getAnchor(),
                containerW: _stageHost.Bounds.Width,
                containerH: _stageHost.Bounds.Height,
                currentSpeed: s.FastForwardMultiplier,
                onSelectSpeed: mult =>
                {
                    float eff = mult <= 0f ? 8.0f : Math.Clamp(mult, 1.5f, 8.0f);
                    s.FastForwardMultiplier = eff;
                    StormGrafxUiState.Instance.SaveSettings(notify: false);
                    if (emu.IsFastForward)
                    {
                        emu.SetFastForward(true, eff);
                    }
                    UpdateFastForwardLabel();
                });
        });

    private SpeedHotkeyGestureHandler CreateRewindGestureHandler(Func<Point> getAnchor) => new(
        isActive: () => StormGrafxUiState.Instance.Emulator.IsRewindActive,
        onSetActive: active =>
        {
            StormGrafxUiState.Instance.Emulator.SetRewindLatched(active);
            UpdateFastForwardLabel();
        },
        onOpenSpeedWheel: () =>
        {
            var s = StormGrafxUiState.Instance.Settings;
            var emu = StormGrafxUiState.Instance.Emulator;
            _speedRadialWheel.Show(
                isRewind: true,
                anchor: getAnchor(),
                containerW: _stageHost.Bounds.Width,
                containerH: _stageHost.Bounds.Height,
                currentSpeed: s.RewindSpeedMultiplier,
                onSelectSpeed: mult =>
                {
                    float eff = Math.Clamp(mult, 0.5f, 4.0f);
                    s.RewindSpeedMultiplier = eff;
                    emu.SetRewindSpeedMultiplier(eff);
                    StormGrafxUiState.Instance.SaveSettings(notify: false);
                });
        });

    private static (TextBlock Label, Button Btn) CreateHudPill(AuroraIconKind icon, string text, Color accent, Action? onClick)
    {
        var btn = new Button
        {
            Height = 28,
            Margin = new Thickness(0, 2, 6, 2),
            Padding = new Thickness(8, 2),
            Background = new SolidColorBrush(Color.FromArgb(40, accent.R, accent.G, accent.B)),
            BorderBrush = new SolidColorBrush(Color.FromArgb(100, accent.R, accent.G, accent.B)),
            BorderThickness = new Thickness(1),
            CornerRadius = new CornerRadius(7),
            Cursor = new Cursor(StandardCursorType.Hand),
            VerticalAlignment = VerticalAlignment.Center
        };
        ToolTip.SetTip(btn, text);
        var s = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 5, VerticalAlignment = VerticalAlignment.Center };
        s.Children.Add(new AuroraVectorIcon { Kind = icon, Size = 13, VerticalAlignment = VerticalAlignment.Center });
        var tb = new TextBlock { Text = text, FontSize = 11, FontWeight = FontWeight.Medium, Foreground = Brushes.White, VerticalAlignment = VerticalAlignment.Center };
        s.Children.Add(tb);
        btn.Content = s;
        if (onClick != null)
        {
            btn.Click += (_, _) =>
            {
                AuroraTactileFeedbackService.Instance.PlayClick();
                onClick();
            };
        }
        return (tb, btn);
    }
}
