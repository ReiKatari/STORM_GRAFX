// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Media.Imaging;
using Avalonia.Platform;
using SkiaSharp;
using StormGrafx.Core.Configuration;
using StormGrafx.Core.Localization;
using StormGrafx.Core.Native;
using StormGrafx.Core.Subsystems;
using StormGrafx.UI.Common;

namespace StormGrafx.UI.Views.Emulation;

public enum HardwareShellForm
{
    TurboGrafx16 = 0,
    PcEngine = 1,
    CoreGrafx = 2,
    TurboDuo = 3,
    SuperGrafx = 4,
    TurboExpress = 5,
    Pcfx = 6,
    NecDesktopCrt = 7,
    TrinitronCrt = 8,
    StormAurora = 9,
}

public sealed record ConsoleSkinPalette(
    string DisplayName,
    SKColor BodyTop,
    SKColor BodyBottom,
    SKColor BezelOuter,
    SKColor BezelInner,
    SKColor AccentColor,
    SKColor SecondaryTrim,
    SKColor TextColor,
    SKColor PowerLedColor,
    HardwareShellForm Form,
    bool IsTranslucent,
    bool IsMetallic,
    string BrandTitle
)
{
    public bool IsHandheld => Form == HardwareShellForm.TurboExpress;
    public bool IsComputerCrt => Form is HardwareShellForm.NecDesktopCrt or HardwareShellForm.TrinitronCrt;
    public bool IsNeon => Form == HardwareShellForm.StormAurora;
}

/// <summary>
/// SkiaSharp photorealistic 3D hardware chassis renderer for all 24 authentic NEC console and computer skins
/// across all 11 NEC systems (TurboGrafx-16, PC Engine, CD-ROM2, SuperGrafx, TurboExpress, PC-FX,
/// PC-6001, PC-6601, PC-8001, PC-8801, PC-9801, and PC-9821).
/// </summary>
public static class GrafxConsoleSkinRenderer
{
    public static string GetLocalizedSkinName(NecConsoleSkin skin) => skin switch
    {
        NecConsoleSkin.None => GrafxLoc.T("SkinNoneLabel"),
        NecConsoleSkin.Tg16Charcoal => GrafxLoc.T("SkinTg16Charcoal"),
        NecConsoleSkin.PceWhite => GrafxLoc.T("SkinPceWhite"),
        NecConsoleSkin.CoreGrafxBlue => GrafxLoc.T("SkinCoreGrafxBlue"),
        NecConsoleSkin.CoreGrafx2Orange => GrafxLoc.T("SkinCoreGrafx2Orange"),
        NecConsoleSkin.PceShuttleGrey => GrafxLoc.T("SkinPceShuttleGrey"),
        NecConsoleSkin.PceLtPortable => GrafxLoc.T("SkinPceLtPortable"),
        NecConsoleSkin.TurboExpressHandheld => GrafxLoc.T("SkinTurboExpressHandheld"),
        NecConsoleSkin.PceGtCarbon => GrafxLoc.T("SkinPceGtCarbon"),
        NecConsoleSkin.NecStormAurora => GrafxLoc.T("SkinNecStormAurora"),
        NecConsoleSkin.Tg16StormCrimson => GrafxLoc.T("SkinTg16StormCrimson"),
        NecConsoleSkin.TurboDuoPro => GrafxLoc.T("SkinTurboDuoPro"),
        NecConsoleSkin.PceDuoRx => GrafxLoc.T("SkinPceDuoRx"),
        NecConsoleSkin.PceCdrom2Unit => GrafxLoc.T("SkinPceCdrom2Unit"),
        NecConsoleSkin.PceDuoBlack => GrafxLoc.T("SkinPceDuoBlack"),
        NecConsoleSkin.PceDuoRWhite => GrafxLoc.T("SkinPceDuoRWhite"),
        NecConsoleSkin.TurboDuoGold => GrafxLoc.T("SkinTurboDuoGold"),
        NecConsoleSkin.LaserActivePacN1 => GrafxLoc.T("SkinLaserActivePacN1"),
        NecConsoleSkin.PceCdSuper => GrafxLoc.T("SkinPceCdSuper"),
        NecConsoleSkin.TgcdStormAzure => GrafxLoc.T("SkinTgcdStormAzure"),
        NecConsoleSkin.TgcdStormObsidian => GrafxLoc.T("SkinTgcdStormObsidian"),
        NecConsoleSkin.SuperGrafxCyber => GrafxLoc.T("SkinSuperGrafxCyber"),
        NecConsoleSkin.SgfxTitanium => GrafxLoc.T("SkinSgfxTitanium"),
        NecConsoleSkin.SgfxStealthBlk => GrafxLoc.T("SkinSgfxStealthBlk"),
        NecConsoleSkin.SgfxNeonViolet => GrafxLoc.T("SkinSgfxNeonViolet"),
        NecConsoleSkin.SgfxSuperCd => GrafxLoc.T("SkinSgfxSuperCd"),
        NecConsoleSkin.SgfxDevUnit => GrafxLoc.T("SkinSgfxDevUnit"),
        NecConsoleSkin.SgfxArcadia => GrafxLoc.T("SkinSgfxArcadia"),
        NecConsoleSkin.SgfxBronzePro => GrafxLoc.T("SkinSgfxBronzePro"),
        NecConsoleSkin.SgfxStormPlasma => GrafxLoc.T("SkinSgfxStormPlasma"),
        NecConsoleSkin.SgfxStormPrism => GrafxLoc.T("SkinSgfxStormPrism"),
        NecConsoleSkin.PcfxTowerWhite => GrafxLoc.T("SkinPcfxTowerWhite"),
        NecConsoleSkin.PcfxDarkEdition => GrafxLoc.T("SkinPcfxDarkEdition"),
        NecConsoleSkin.PcfxGaBoard => GrafxLoc.T("SkinPcfxGaBoard"),
        NecConsoleSkin.PcfxPearlSilver => GrafxLoc.T("SkinPcfxPearlSilver"),
        NecConsoleSkin.PcfxMidnightBlue => GrafxLoc.T("SkinPcfxMidnightBlue"),
        NecConsoleSkin.PcfxChampagnePro => GrafxLoc.T("SkinPcfxChampagnePro"),
        NecConsoleSkin.PcfxRubyLimited => GrafxLoc.T("SkinPcfxRubyLimited"),
        NecConsoleSkin.PcfxCrystalIce => GrafxLoc.T("SkinPcfxCrystalIce"),
        NecConsoleSkin.PcfxStormQuantum => GrafxLoc.T("SkinPcfxStormQuantum"),
        NecConsoleSkin.PcfxStormViolet => GrafxLoc.T("SkinPcfxStormViolet"),
        NecConsoleSkin.Pc6001Classic => GrafxLoc.T("SkinPc6001Classic"),
        NecConsoleSkin.Pc6001Mk2 => GrafxLoc.T("SkinPc6001Mk2"),
        NecConsoleSkin.Pc6001Mk2Sr => GrafxLoc.T("SkinPc6001Mk2Sr"),
        NecConsoleSkin.Pc6601Classic => GrafxLoc.T("SkinPc6601Classic"),
        NecConsoleSkin.Pc6601Sr => GrafxLoc.T("SkinPc6601Sr"),
        NecConsoleSkin.Pc6001GreenCrt => GrafxLoc.T("SkinPc6001GreenCrt"),
        NecConsoleSkin.Pc6001AmberCrt => GrafxLoc.T("SkinPc6001AmberCrt"),
        NecConsoleSkin.Pc6001SmokeGray => GrafxLoc.T("SkinPc6001SmokeGray"),
        NecConsoleSkin.Pc6001StormEmerald => GrafxLoc.T("SkinPc6001StormEmerald"),
        NecConsoleSkin.Pc6001StormNeon => GrafxLoc.T("SkinPc6001StormNeon"),
        NecConsoleSkin.Pc8001Beige => GrafxLoc.T("SkinPc8001Beige"),
        NecConsoleSkin.Pc8001Mk2 => GrafxLoc.T("SkinPc8001Mk2"),
        NecConsoleSkin.Pc8001Mk2Sr => GrafxLoc.T("SkinPc8001Mk2Sr"),
        NecConsoleSkin.Pc8001ProGray => GrafxLoc.T("SkinPc8001ProGray"),
        NecConsoleSkin.Pc8001GreenCrt => GrafxLoc.T("SkinPc8001GreenCrt"),
        NecConsoleSkin.Pc8001AmberCrt => GrafxLoc.T("SkinPc8001AmberCrt"),
        NecConsoleSkin.Pc8001MonoCrt => GrafxLoc.T("SkinPc8001MonoCrt"),
        NecConsoleSkin.Pc8001OnyxDev => GrafxLoc.T("SkinPc8001OnyxDev"),
        NecConsoleSkin.Pc8001StormMagenta => GrafxLoc.T("SkinPc8001StormMagenta"),
        NecConsoleSkin.Pc8001StormCobalt => GrafxLoc.T("SkinPc8001StormCobalt"),
        NecConsoleSkin.Pc8801Mk2Sr => GrafxLoc.T("SkinPc8801Mk2Sr"),
        NecConsoleSkin.Pc8801Ma2 => GrafxLoc.T("SkinPc8801Ma2"),
        NecConsoleSkin.Pc8801Fh => GrafxLoc.T("SkinPc8801Fh"),
        NecConsoleSkin.Pc8801Mh => GrafxLoc.T("SkinPc8801Mh"),
        NecConsoleSkin.Pc8801Fa => GrafxLoc.T("SkinPc8801Fa"),
        NecConsoleSkin.Pc8801Va => GrafxLoc.T("SkinPc8801Va"),
        NecConsoleSkin.Pc8801Mc => GrafxLoc.T("SkinPc8801Mc"),
        NecConsoleSkin.Pc8801GreenCrt => GrafxLoc.T("SkinPc8801GreenCrt"),
        NecConsoleSkin.Pc8801StormRuby => GrafxLoc.T("SkinPc8801StormRuby"),
        NecConsoleSkin.Pc8801StormOnyx => GrafxLoc.T("SkinPc8801StormOnyx"),
        NecConsoleSkin.Pc9801Vm => GrafxLoc.T("SkinPc9801Vm"),
        NecConsoleSkin.Pc9801AmberCrt => GrafxLoc.T("SkinPc9801AmberCrt"),
        NecConsoleSkin.Pc9801GreenCrt => GrafxLoc.T("SkinPc9801GreenCrt"),
        NecConsoleSkin.Pc9801Vx => GrafxLoc.T("SkinPc9801Vx"),
        NecConsoleSkin.Pc9801Ux => GrafxLoc.T("SkinPc9801Ux"),
        NecConsoleSkin.Pc9801Rx => GrafxLoc.T("SkinPc9801Rx"),
        NecConsoleSkin.Pc9801Dx => GrafxLoc.T("SkinPc9801Dx"),
        NecConsoleSkin.Pc9801DoPlus => GrafxLoc.T("SkinPc9801DoPlus"),
        NecConsoleSkin.Pc9801StormGold => GrafxLoc.T("SkinPc9801StormGold"),
        NecConsoleSkin.Pc9801StormCarbon => GrafxLoc.T("SkinPc9801StormCarbon"),
        NecConsoleSkin.Pc9821Ra => GrafxLoc.T("SkinPc9821Ra"),
        NecConsoleSkin.Pc9821Ap => GrafxLoc.T("SkinPc9821Ap"),
        NecConsoleSkin.Pc9821As => GrafxLoc.T("SkinPc9821As"),
        NecConsoleSkin.Pc9821Ce => GrafxLoc.T("SkinPc9821Ce"),
        NecConsoleSkin.Pc9821Na => GrafxLoc.T("SkinPc9821Na"),
        NecConsoleSkin.Pc9821V13 => GrafxLoc.T("SkinPc9821V13"),
        NecConsoleSkin.Pc9821Valuestar => GrafxLoc.T("SkinPc9821Valuestar"),
        NecConsoleSkin.Pc9821MatteBlack => GrafxLoc.T("SkinPc9821MatteBlack"),
        NecConsoleSkin.Pc9821StormIce => GrafxLoc.T("SkinPc9821StormIce"),
        NecConsoleSkin.Pc9821StormTitan => GrafxLoc.T("SkinPc9821StormTitan"),
        NecConsoleSkin.TrinitronCrt => GrafxLoc.T("SkinTrinitronCrt"),
        _ => skin.ToString(),
    };

    public static ConsoleSkinPalette GetPalette(NecConsoleSkin skin) => skin switch
    {
        NecConsoleSkin.Tg16Charcoal => new("TurboGrafx-16 Charcoal", SKColor.Parse("#23262E"), SKColor.Parse("#111318"), SKColor.Parse("#3D4250"), SKColor.Parse("#151820"), SKColor.Parse("#FF5500"), SKColor.Parse("#94A3B8"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#FF5500"), HardwareShellForm.TurboGrafx16, false, false, "NEC TURBOGRAFX-16"),
        NecConsoleSkin.PceWhite => new("PC Engine White", SKColor.Parse("#F2F0E8"), SKColor.Parse("#C9C5B9"), SKColor.Parse("#94A3B8"), SKColor.Parse("#1E222B"), SKColor.Parse("#E11D48"), SKColor.Parse("#2563EB"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#EF4444"), HardwareShellForm.PcEngine, false, false, "NEC PC ENGINE"),
        NecConsoleSkin.CoreGrafxBlue => new("PC Engine CoreGrafx", SKColor.Parse("#2C323E"), SKColor.Parse("#161A22"), SKColor.Parse("#0EA5E9"), SKColor.Parse("#141821"), SKColor.Parse("#00B4D8"), SKColor.Parse("#475569"), SKColor.Parse("#E0F2FE"), SKColor.Parse("#00E5FF"), HardwareShellForm.CoreGrafx, false, false, "COREGRAFX"),
        NecConsoleSkin.CoreGrafx2Orange => new("PC Engine CoreGrafx II", SKColor.Parse("#383B44"), SKColor.Parse("#1C1E24"), SKColor.Parse("#F97316"), SKColor.Parse("#181920"), SKColor.Parse("#FB923C"), SKColor.Parse("#64748B"), SKColor.Parse("#FFF7ED"), SKColor.Parse("#F97316"), HardwareShellForm.CoreGrafx, false, false, "COREGRAFX II"),
        NecConsoleSkin.PceShuttleGrey => new("PC Engine Shuttle", SKColor.Parse("#3B4252"), SKColor.Parse("#1B202B"), SKColor.Parse("#64748B"), SKColor.Parse("#141822"), SKColor.Parse("#38BDF8"), SKColor.Parse("#94A3B8"), SKColor.Parse("#F1F5F9"), SKColor.Parse("#22D3EE"), HardwareShellForm.CoreGrafx, false, true, "PC ENGINE SHUTTLE"),
        NecConsoleSkin.PceLtPortable => new("PC Engine LT Clamshell", SKColor.Parse("#2B303B"), SKColor.Parse("#12151C"), SKColor.Parse("#475569"), SKColor.Parse("#0E1118"), SKColor.Parse("#F43F5E"), SKColor.Parse("#94A3B8"), SKColor.Parse("#FFF1F2"), SKColor.Parse("#FB7185"), HardwareShellForm.TurboExpress, false, true, "PC ENGINE LT"),
        NecConsoleSkin.TurboExpressHandheld => new("NEC TurboExpress", SKColor.Parse("#272932"), SKColor.Parse("#121318"), SKColor.Parse("#4B5563"), SKColor.Parse("#14161D"), SKColor.Parse("#F59E0B"), SKColor.Parse("#EF4444"), SKColor.Parse("#FEF3C7"), SKColor.Parse("#EF4444"), HardwareShellForm.TurboExpress, false, false, "NEC TURBOEXPRESS"),
        NecConsoleSkin.PceGtCarbon => new("PC Engine GT Carbon", SKColor.Parse("#1E222A"), SKColor.Parse("#0B0D12"), SKColor.Parse("#64748B"), SKColor.Parse("#0F1117"), SKColor.Parse("#EF4444"), SKColor.Parse("#38BDF8"), SKColor.Parse("#F1F5F9"), SKColor.Parse("#EF4444"), HardwareShellForm.TurboExpress, true, true, "PC ENGINE GT"),
        NecConsoleSkin.NecStormAurora => new("STORM GRAFX AURORA", SKColor.Parse("#0D1528"), SKColor.Parse("#050812"), SKColor.Parse("#00E5FF"), SKColor.Parse("#070B16"), SKColor.Parse("#00E5FF"), SKColor.Parse("#FF5500"), SKColor.Parse("#E0F2FE"), SKColor.Parse("#00E5FF"), HardwareShellForm.StormAurora, false, false, "STORM GRAFX AURORA"),
        NecConsoleSkin.Tg16StormCrimson => new("TG-16 STORM CRIMSON", SKColor.Parse("#1E0B14"), SKColor.Parse("#0A0408"), SKColor.Parse("#F43F5E"), SKColor.Parse("#12070C"), SKColor.Parse("#FB7185"), SKColor.Parse("#F97316"), SKColor.Parse("#FFE4E6"), SKColor.Parse("#F43F5E"), HardwareShellForm.StormAurora, true, true, "TG-16 STORM CRIMSON"),
        NecConsoleSkin.TurboDuoPro => new("TurboDuo CD-ROM2", SKColor.Parse("#1F232C"), SKColor.Parse("#0D1016"), SKColor.Parse("#0284C7"), SKColor.Parse("#10141E"), SKColor.Parse("#38BDF8"), SKColor.Parse("#0F766E"), SKColor.Parse("#E0F2FE"), SKColor.Parse("#22D3EE"), HardwareShellForm.TurboDuo, false, true, "NEC TURBODUO"),
        NecConsoleSkin.PceDuoRx => new("PC Engine Duo-RX", SKColor.Parse("#E2E8F0"), SKColor.Parse("#94A3B8"), SKColor.Parse("#475569"), SKColor.Parse("#1A1F2B"), SKColor.Parse("#10B981"), SKColor.Parse("#2563EB"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#10B981"), HardwareShellForm.TurboDuo, false, true, "PC ENGINE DUO-RX"),
        NecConsoleSkin.PceCdrom2Unit => new("PC Engine CD-ROM2", SKColor.Parse("#EAE6DC"), SKColor.Parse("#B6B0A2"), SKColor.Parse("#64748B"), SKColor.Parse("#181B24"), SKColor.Parse("#DC2626"), SKColor.Parse("#3B82F6"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#EF4444"), HardwareShellForm.TurboDuo, false, false, "CD-ROM2 SYSTEM"),
        NecConsoleSkin.PceDuoBlack => new("PC Engine Duo Black", SKColor.Parse("#1A1D24"), SKColor.Parse("#090B0F"), SKColor.Parse("#334155"), SKColor.Parse("#0E1118"), SKColor.Parse("#06B6D4"), SKColor.Parse("#6366F1"), SKColor.Parse("#ECFEFF"), SKColor.Parse("#22D3EE"), HardwareShellForm.TurboDuo, false, false, "PC ENGINE DUO"),
        NecConsoleSkin.PceDuoRWhite => new("PC Engine Duo-R", SKColor.Parse("#F1F5F9"), SKColor.Parse("#CBD5E1"), SKColor.Parse("#64748B"), SKColor.Parse("#1E293B"), SKColor.Parse("#2563EB"), SKColor.Parse("#0EA5E9"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#38BDF8"), HardwareShellForm.TurboDuo, false, false, "PC ENGINE DUO-R"),
        NecConsoleSkin.TurboDuoGold => new("TurboDuo Champagne Gold", SKColor.Parse("#3B3424"), SKColor.Parse("#19150E"), SKColor.Parse("#D97706"), SKColor.Parse("#16120B"), SKColor.Parse("#FBBF24"), SKColor.Parse("#92400E"), SKColor.Parse("#FEF3C7"), SKColor.Parse("#F59E0B"), HardwareShellForm.TurboDuo, false, true, "TURBODUO GOLD"),
        NecConsoleSkin.LaserActivePacN1 => new("LaserActive PAC-N1", SKColor.Parse("#1B2028"), SKColor.Parse("#0A0D12"), SKColor.Parse("#38BDF8"), SKColor.Parse("#0E131B"), SKColor.Parse("#38BDF8"), SKColor.Parse("#10B981"), SKColor.Parse("#E0F2FE"), SKColor.Parse("#0EA5E9"), HardwareShellForm.TurboDuo, false, true, "LASERACTIVE PAC-N1"),
        NecConsoleSkin.PceCdSuper => new("Super CD-ROM2 Deck", SKColor.Parse("#D6D3CD"), SKColor.Parse("#9D9890"), SKColor.Parse("#1D4ED8"), SKColor.Parse("#171922"), SKColor.Parse("#3B82F6"), SKColor.Parse("#F97316"), SKColor.Parse("#EFF6FF"), SKColor.Parse("#2563EB"), HardwareShellForm.TurboDuo, false, false, "SUPER CD-ROM2"),
        NecConsoleSkin.TgcdStormAzure => new("TG-CD STORM AZURE", SKColor.Parse("#0B192C"), SKColor.Parse("#050B16"), SKColor.Parse("#38BDF8"), SKColor.Parse("#07101F"), SKColor.Parse("#00E5FF"), SKColor.Parse("#3B82F6"), SKColor.Parse("#E0F2FE"), SKColor.Parse("#38BDF8"), HardwareShellForm.StormAurora, true, true, "TG-CD STORM AZURE"),
        NecConsoleSkin.TgcdStormObsidian => new("TG-CD STORM OBSIDIAN", SKColor.Parse("#151722"), SKColor.Parse("#07080D"), SKColor.Parse("#A855F7"), SKColor.Parse("#0C0D16"), SKColor.Parse("#C084FC"), SKColor.Parse("#22D3EE"), SKColor.Parse("#F3E8FF"), SKColor.Parse("#A855F7"), HardwareShellForm.StormAurora, false, true, "TG-CD STORM OBSIDIAN"),
        NecConsoleSkin.SuperGrafxCyber => new("NEC SuperGrafx", SKColor.Parse("#221E33"), SKColor.Parse("#100E1B"), SKColor.Parse("#7C3AED"), SKColor.Parse("#141221"), SKColor.Parse("#A855F7"), SKColor.Parse("#38BDF8"), SKColor.Parse("#F3E8FF"), SKColor.Parse("#A855F7"), HardwareShellForm.SuperGrafx, false, true, "NEC SUPERGRAFX"),
        NecConsoleSkin.SgfxTitanium => new("SuperGrafx Titanium", SKColor.Parse("#3A404D"), SKColor.Parse("#1B1F27"), SKColor.Parse("#94A3B8"), SKColor.Parse("#12151C"), SKColor.Parse("#38BDF8"), SKColor.Parse("#64748B"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#0EA5E9"), HardwareShellForm.SuperGrafx, false, true, "SUPERGRAFX TITANIUM"),
        NecConsoleSkin.SgfxStealthBlk => new("SuperGrafx Stealth Black", SKColor.Parse("#17191F"), SKColor.Parse("#08090C"), SKColor.Parse("#475569"), SKColor.Parse("#0D0F14"), SKColor.Parse("#EF4444"), SKColor.Parse("#334155"), SKColor.Parse("#F1F5F9"), SKColor.Parse("#EF4444"), HardwareShellForm.SuperGrafx, false, false, "SUPERGRAFX STEALTH"),
        NecConsoleSkin.SgfxNeonViolet => new("SuperGrafx Neon Violet", SKColor.Parse("#29183D"), SKColor.Parse("#12091E"), SKColor.Parse("#C026D3"), SKColor.Parse("#150D24"), SKColor.Parse("#E879F9"), SKColor.Parse("#38BDF8"), SKColor.Parse("#FAE8FF"), SKColor.Parse("#D946EF"), HardwareShellForm.SuperGrafx, true, false, "SUPERGRAFX VIOLET"),
        NecConsoleSkin.SgfxSuperCd => new("SuperGrafx Super CD", SKColor.Parse("#252936"), SKColor.Parse("#11131B"), SKColor.Parse("#2563EB"), SKColor.Parse("#131622"), SKColor.Parse("#60A5FA"), SKColor.Parse("#A855F7"), SKColor.Parse("#EFF6FF"), SKColor.Parse("#3B82F6"), HardwareShellForm.SuperGrafx, false, true, "SUPERGRAFX SCD2"),
        NecConsoleSkin.SgfxDevUnit => new("SuperGrafx Dev Kit", SKColor.Parse("#373B42"), SKColor.Parse("#1A1D22"), SKColor.Parse("#F59E0B"), SKColor.Parse("#14161A"), SKColor.Parse("#FBBF24"), SKColor.Parse("#64748B"), SKColor.Parse("#FEF3C7"), SKColor.Parse("#F59E0B"), HardwareShellForm.SuperGrafx, false, true, "SUPERGRAFX DEV"),
        NecConsoleSkin.SgfxArcadia => new("SuperGrafx Arcadia", SKColor.Parse("#1E293B"), SKColor.Parse("#0B111E"), SKColor.Parse("#10B981"), SKColor.Parse("#0F172A"), SKColor.Parse("#34D399"), SKColor.Parse("#38BDF8"), SKColor.Parse("#ECFDF5"), SKColor.Parse("#10B981"), HardwareShellForm.SuperGrafx, false, false, "SUPERGRAFX ARCADIA"),
        NecConsoleSkin.SgfxBronzePro => new("SuperGrafx Bronze Pro", SKColor.Parse("#3B2B23"), SKColor.Parse("#1A120E"), SKColor.Parse("#EA580C"), SKColor.Parse("#16100D"), SKColor.Parse("#FB923C"), SKColor.Parse("#78716C"), SKColor.Parse("#FFEDD5"), SKColor.Parse("#F97316"), HardwareShellForm.SuperGrafx, false, true, "SUPERGRAFX BRONZE"),
        NecConsoleSkin.SgfxStormPlasma => new("SuperGrafx STORM PLASMA", SKColor.Parse("#170F2E"), SKColor.Parse("#080514"), SKColor.Parse("#A855F7"), SKColor.Parse("#0D091B"), SKColor.Parse("#22D3EE"), SKColor.Parse("#E879F9"), SKColor.Parse("#E0F2FE"), SKColor.Parse("#22D3EE"), HardwareShellForm.StormAurora, true, true, "SGFX STORM PLASMA"),
        NecConsoleSkin.SgfxStormPrism => new("SuperGrafx STORM PRISM", SKColor.Parse("#131C2B"), SKColor.Parse("#070B13"), SKColor.Parse("#EC4899"), SKColor.Parse("#0C111C"), SKColor.Parse("#F472B6"), SKColor.Parse("#38BDF8"), SKColor.Parse("#FCE7F3"), SKColor.Parse("#EC4899"), HardwareShellForm.StormAurora, false, true, "SGFX STORM PRISM"),
        NecConsoleSkin.PcfxTowerWhite => new("NEC PC-FX White", SKColor.Parse("#E8E6DE"), SKColor.Parse("#B8B4A8"), SKColor.Parse("#4F46E5"), SKColor.Parse("#1A1C26"), SKColor.Parse("#6366F1"), SKColor.Parse("#E11D48"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#22C55E"), HardwareShellForm.Pcfx, false, false, "NEC PC-FX"),
        NecConsoleSkin.PcfxDarkEdition => new("NEC PC-FX Dark", SKColor.Parse("#212333"), SKColor.Parse("#0E1019"), SKColor.Parse("#6366F1"), SKColor.Parse("#11131E"), SKColor.Parse("#818CF8"), SKColor.Parse("#EC4899"), SKColor.Parse("#E0E7FF"), SKColor.Parse("#38BDF8"), HardwareShellForm.Pcfx, false, true, "NEC PC-FX GA"),
        NecConsoleSkin.PcfxGaBoard => new("NEC PC-FXGA Dev", SKColor.Parse("#1D2A24"), SKColor.Parse("#0C1410"), SKColor.Parse("#10B981"), SKColor.Parse("#101915"), SKColor.Parse("#34D399"), SKColor.Parse("#6366F1"), SKColor.Parse("#ECFDF5"), SKColor.Parse("#10B981"), HardwareShellForm.Pcfx, false, true, "NEC PC-FXGA"),
        NecConsoleSkin.PcfxPearlSilver => new("PC-FX Pearl Silver", SKColor.Parse("#DCE2EC"), SKColor.Parse("#98A3B5"), SKColor.Parse("#64748B"), SKColor.Parse("#1B212E"), SKColor.Parse("#4F46E5"), SKColor.Parse("#0EA5E9"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#38BDF8"), HardwareShellForm.Pcfx, false, true, "PC-FX PEARL"),
        NecConsoleSkin.PcfxMidnightBlue => new("PC-FX Midnight Blue", SKColor.Parse("#131D38"), SKColor.Parse("#070C1B"), SKColor.Parse("#3B82F6"), SKColor.Parse("#0B1124"), SKColor.Parse("#60A5FA"), SKColor.Parse("#EC4899"), SKColor.Parse("#EFF6FF"), SKColor.Parse("#38BDF8"), HardwareShellForm.Pcfx, false, true, "PC-FX MIDNIGHT"),
        NecConsoleSkin.PcfxChampagnePro => new("PC-FX Champagne Pro", SKColor.Parse("#D6CBB8"), SKColor.Parse("#9B8F7A"), SKColor.Parse("#B45309"), SKColor.Parse("#1D1912"), SKColor.Parse("#F59E0B"), SKColor.Parse("#4F46E5"), SKColor.Parse("#FEF3C7"), SKColor.Parse("#F59E0B"), HardwareShellForm.Pcfx, false, true, "PC-FX CHAMPAGNE"),
        NecConsoleSkin.PcfxRubyLimited => new("PC-FX Ruby Limited", SKColor.Parse("#321521"), SKColor.Parse("#16080E"), SKColor.Parse("#E11D48"), SKColor.Parse("#1A0B12"), SKColor.Parse("#FB7185"), SKColor.Parse("#818CF8"), SKColor.Parse("#FFE4E6"), SKColor.Parse("#F43F5E"), HardwareShellForm.Pcfx, false, false, "PC-FX RUBY"),
        NecConsoleSkin.PcfxCrystalIce => new("PC-FX Crystal Ice", SKColor.Parse("#1D2C3A"), SKColor.Parse("#0C141D"), SKColor.Parse("#22D3EE"), SKColor.Parse("#101B26"), SKColor.Parse("#67E8F9"), SKColor.Parse("#818CF8"), SKColor.Parse("#ECFEFF"), SKColor.Parse("#22D3EE"), HardwareShellForm.Pcfx, true, true, "PC-FX CRYSTAL"),
        NecConsoleSkin.PcfxStormQuantum => new("PC-FX STORM QUANTUM", SKColor.Parse("#11162B"), SKColor.Parse("#050712"), SKColor.Parse("#6366F1"), SKColor.Parse("#090D1A"), SKColor.Parse("#00E5FF"), SKColor.Parse("#EC4899"), SKColor.Parse("#E0E7FF"), SKColor.Parse("#00E5FF"), HardwareShellForm.StormAurora, true, true, "PC-FX STORM QUANTUM"),
        NecConsoleSkin.PcfxStormViolet => new("PC-FX STORM VIOLET", SKColor.Parse("#1E1433"), SKColor.Parse("#090612"), SKColor.Parse("#8B5CF6"), SKColor.Parse("#0F0A1C"), SKColor.Parse("#A78BFA"), SKColor.Parse("#38BDF8"), SKColor.Parse("#EDE9FE"), SKColor.Parse("#8B5CF6"), HardwareShellForm.StormAurora, false, true, "PC-FX STORM VIOLET"),
        NecConsoleSkin.Pc6001Classic => new("NEC PC-6001 Classic", SKColor.Parse("#D8D0C0"), SKColor.Parse("#A49A86"), SKColor.Parse("#57534E"), SKColor.Parse("#17191C"), SKColor.Parse("#10B981"), SKColor.Parse("#78716C"), SKColor.Parse("#ECFDF5"), SKColor.Parse("#22C55E"), HardwareShellForm.NecDesktopCrt, false, false, "NEC PC-6001"),
        NecConsoleSkin.Pc6001Mk2 => new("NEC PC-6001mkII", SKColor.Parse("#C9C4BA"), SKColor.Parse("#8C877E"), SKColor.Parse("#44403C"), SKColor.Parse("#16181D"), SKColor.Parse("#34D399"), SKColor.Parse("#E11D48"), SKColor.Parse("#ECFDF5"), SKColor.Parse("#10B981"), HardwareShellForm.NecDesktopCrt, false, false, "NEC PC-6001MKII"),
        NecConsoleSkin.Pc6001Mk2Sr => new("NEC PC-6001mkIISR", SKColor.Parse("#2B2D35"), SKColor.Parse("#14151B"), SKColor.Parse("#10B981"), SKColor.Parse("#12151B"), SKColor.Parse("#34D399"), SKColor.Parse("#F59E0B"), SKColor.Parse("#ECFDF5"), SKColor.Parse("#10B981"), HardwareShellForm.NecDesktopCrt, false, true, "NEC PC-6001MKIISR"),
        NecConsoleSkin.Pc6601Classic => new("NEC PC-6601", SKColor.Parse("#E4DFD3"), SKColor.Parse("#B0A99A"), SKColor.Parse("#0D9488"), SKColor.Parse("#161B1D"), SKColor.Parse("#14B8A6"), SKColor.Parse("#64748B"), SKColor.Parse("#F0FDFA"), SKColor.Parse("#14B8A6"), HardwareShellForm.NecDesktopCrt, false, false, "NEC PC-6601"),
        NecConsoleSkin.Pc6601Sr => new("NEC PC-6601SR", SKColor.Parse("#2B2F3A"), SKColor.Parse("#14171E"), SKColor.Parse("#14B8A6"), SKColor.Parse("#11151B"), SKColor.Parse("#2DD4BF"), SKColor.Parse("#64748B"), SKColor.Parse("#CCFBF1"), SKColor.Parse("#14B8A6"), HardwareShellForm.NecDesktopCrt, false, true, "NEC MR.PC PC-6601SR"),
        NecConsoleSkin.Pc6001GreenCrt => new("PC-6001 Green CRT", SKColor.Parse("#1B2A21"), SKColor.Parse("#0C140F"), SKColor.Parse("#22C55E"), SKColor.Parse("#0A110D"), SKColor.Parse("#4ADE80"), SKColor.Parse("#166534"), SKColor.Parse("#DCFCE7"), SKColor.Parse("#22C55E"), HardwareShellForm.NecDesktopCrt, false, false, "PC-6001 GREEN CRT"),
        NecConsoleSkin.Pc6001AmberCrt => new("PC-6001 Amber CRT", SKColor.Parse("#32271D"), SKColor.Parse("#17110B"), SKColor.Parse("#F59E0B"), SKColor.Parse("#130D07"), SKColor.Parse("#FBBF24"), SKColor.Parse("#92400E"), SKColor.Parse("#FEF3C7"), SKColor.Parse("#F59E0B"), HardwareShellForm.NecDesktopCrt, false, false, "PC-6001 AMBER CRT"),
        NecConsoleSkin.Pc6001SmokeGray => new("PC-6001 Smoke Gray", SKColor.Parse("#474B54"), SKColor.Parse("#22252B"), SKColor.Parse("#64748B"), SKColor.Parse("#14161A"), SKColor.Parse("#38BDF8"), SKColor.Parse("#94A3B8"), SKColor.Parse("#F1F5F9"), SKColor.Parse("#22C55E"), HardwareShellForm.NecDesktopCrt, true, false, "PC-6001 SMOKE"),
        NecConsoleSkin.Pc6001StormEmerald => new("PC-6001 STORM EMERALD", SKColor.Parse("#0A2018"), SKColor.Parse("#040E0A"), SKColor.Parse("#10B981"), SKColor.Parse("#06140E"), SKColor.Parse("#34D399"), SKColor.Parse("#00E5FF"), SKColor.Parse("#ECFDF5"), SKColor.Parse("#10B981"), HardwareShellForm.StormAurora, true, true, "PC-6001 STORM EMERALD"),
        NecConsoleSkin.Pc6001StormNeon => new("PC-6001 STORM NEON", SKColor.Parse("#0E1729"), SKColor.Parse("#050912"), SKColor.Parse("#2DD4BF"), SKColor.Parse("#080E1A"), SKColor.Parse("#5EEAD4"), SKColor.Parse("#F43F5E"), SKColor.Parse("#CCFBF1"), SKColor.Parse("#2DD4BF"), HardwareShellForm.StormAurora, false, true, "PC-6001 STORM NEON"),
        NecConsoleSkin.Pc8001Beige => new("NEC PC-8001 Beige", SKColor.Parse("#DDD5C5"), SKColor.Parse("#ADA492"), SKColor.Parse("#52525B"), SKColor.Parse("#18181B"), SKColor.Parse("#EC4899"), SKColor.Parse("#71717A"), SKColor.Parse("#FDF2F8"), SKColor.Parse("#22C55E"), HardwareShellForm.NecDesktopCrt, false, false, "NEC PC-8001"),
        NecConsoleSkin.Pc8001Mk2 => new("NEC PC-8001mkII", SKColor.Parse("#D4CDC0"), SKColor.Parse("#9E9689"), SKColor.Parse("#3F3F46"), SKColor.Parse("#15161B"), SKColor.Parse("#F472B6"), SKColor.Parse("#2563EB"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#22C55E"), HardwareShellForm.NecDesktopCrt, false, false, "NEC PC-8001MKII"),
        NecConsoleSkin.Pc8001Mk2Sr => new("NEC PC-8001mkIISR", SKColor.Parse("#2E2B33"), SKColor.Parse("#16141A"), SKColor.Parse("#EC4899"), SKColor.Parse("#131118"), SKColor.Parse("#F472B6"), SKColor.Parse("#38BDF8"), SKColor.Parse("#FDF2F8"), SKColor.Parse("#EC4899"), HardwareShellForm.NecDesktopCrt, false, true, "NEC PC-8001MKIISR"),
        NecConsoleSkin.Pc8001ProGray => new("NEC PC-8001 Pro Gray", SKColor.Parse("#525661"), SKColor.Parse("#282B33"), SKColor.Parse("#94A3B8"), SKColor.Parse("#15171D"), SKColor.Parse("#F43F5E"), SKColor.Parse("#64748B"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#22C55E"), HardwareShellForm.NecDesktopCrt, false, true, "NEC PC-8001 PRO"),
        NecConsoleSkin.Pc8001GreenCrt => new("PC-8001 Green CRT", SKColor.Parse("#1D2B22"), SKColor.Parse("#0C1510"), SKColor.Parse("#22C55E"), SKColor.Parse("#09120D"), SKColor.Parse("#4ADE80"), SKColor.Parse("#166534"), SKColor.Parse("#DCFCE7"), SKColor.Parse("#22C55E"), HardwareShellForm.NecDesktopCrt, false, false, "PC-8001 GREEN CRT"),
        NecConsoleSkin.Pc8001AmberCrt => new("PC-8001 Amber CRT", SKColor.Parse("#33281D"), SKColor.Parse("#18120B"), SKColor.Parse("#F59E0B"), SKColor.Parse("#140E07"), SKColor.Parse("#FBBF24"), SKColor.Parse("#92400E"), SKColor.Parse("#FEF3C7"), SKColor.Parse("#F59E0B"), HardwareShellForm.NecDesktopCrt, false, false, "PC-8001 AMBER CRT"),
        NecConsoleSkin.Pc8001MonoCrt => new("PC-8001 Mono CRT", SKColor.Parse("#272A30"), SKColor.Parse("#111318"), SKColor.Parse("#94A3B8"), SKColor.Parse("#0E1014"), SKColor.Parse("#E2E8F0"), SKColor.Parse("#64748B"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#38BDF8"), HardwareShellForm.NecDesktopCrt, false, false, "PC-8001 MONO CRT"),
        NecConsoleSkin.Pc8001OnyxDev => new("PC-8001 Onyx Dev", SKColor.Parse("#1B1C22"), SKColor.Parse("#090A0D"), SKColor.Parse("#DB2777"), SKColor.Parse("#0F1015"), SKColor.Parse("#F472B6"), SKColor.Parse("#475569"), SKColor.Parse("#FCE7F3"), SKColor.Parse("#EC4899"), HardwareShellForm.NecDesktopCrt, false, true, "PC-8001 ONYX"),
        NecConsoleSkin.Pc8001StormMagenta => new("PC-8001 STORM MAGENTA", SKColor.Parse("#230E24"), SKColor.Parse("#0C040D"), SKColor.Parse("#EC4899"), SKColor.Parse("#130714"), SKColor.Parse("#F472B6"), SKColor.Parse("#00E5FF"), SKColor.Parse("#FDF2F8"), SKColor.Parse("#EC4899"), HardwareShellForm.StormAurora, true, true, "PC-8001 STORM MAGENTA"),
        NecConsoleSkin.Pc8001StormCobalt => new("PC-8001 STORM COBALT", SKColor.Parse("#0E1832"), SKColor.Parse("#050814"), SKColor.Parse("#3B82F6"), SKColor.Parse("#080E1F"), SKColor.Parse("#60A5FA"), SKColor.Parse("#F472B6"), SKColor.Parse("#EFF6FF"), SKColor.Parse("#3B82F6"), HardwareShellForm.StormAurora, false, true, "PC-8001 STORM COBALT"),
        NecConsoleSkin.Pc8801Mk2Sr => new("NEC PC-8801mkIISR", SKColor.Parse("#2E2C2A"), SKColor.Parse("#171615"), SKColor.Parse("#E11D48"), SKColor.Parse("#141316"), SKColor.Parse("#FB7185"), SKColor.Parse("#64748B"), SKColor.Parse("#FFF1F2"), SKColor.Parse("#EF4444"), HardwareShellForm.NecDesktopCrt, false, false, "NEC PC-8801MKIISR"),
        NecConsoleSkin.Pc8801Ma2 => new("NEC PC-8801MA2", SKColor.Parse("#DCD8CE"), SKColor.Parse("#A7A297"), SKColor.Parse("#9F1239"), SKColor.Parse("#171519"), SKColor.Parse("#E11D48"), SKColor.Parse("#334155"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#22C55E"), HardwareShellForm.NecDesktopCrt, false, false, "NEC PC-8801MA2"),
        NecConsoleSkin.Pc8801Fh => new("NEC PC-8801FH", SKColor.Parse("#E3DFD6"), SKColor.Parse("#ABA69B"), SKColor.Parse("#BE123C"), SKColor.Parse("#18151B"), SKColor.Parse("#F43F5E"), SKColor.Parse("#475569"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#22C55E"), HardwareShellForm.NecDesktopCrt, false, false, "NEC PC-8801FH"),
        NecConsoleSkin.Pc8801Mh => new("NEC PC-8801MH", SKColor.Parse("#24262E"), SKColor.Parse("#101116"), SKColor.Parse("#F43F5E"), SKColor.Parse("#121318"), SKColor.Parse("#FB7185"), SKColor.Parse("#94A3B8"), SKColor.Parse("#FFF1F2"), SKColor.Parse("#EF4444"), HardwareShellForm.NecDesktopCrt, false, true, "NEC PC-8801MH"),
        NecConsoleSkin.Pc8801Fa => new("NEC PC-8801FA", SKColor.Parse("#D6D1C6"), SKColor.Parse("#9D978B"), SKColor.Parse("#2563EB"), SKColor.Parse("#151822"), SKColor.Parse("#3B82F6"), SKColor.Parse("#E11D48"), SKColor.Parse("#EFF6FF"), SKColor.Parse("#22C55E"), HardwareShellForm.NecDesktopCrt, false, false, "NEC PC-8801FA"),
        NecConsoleSkin.Pc8801Va => new("NEC PC-88VA", SKColor.Parse("#2C2F3A"), SKColor.Parse("#13151B"), SKColor.Parse("#F97316"), SKColor.Parse("#14161D"), SKColor.Parse("#FB923C"), SKColor.Parse("#E11D48"), SKColor.Parse("#FFF7ED"), SKColor.Parse("#F97316"), HardwareShellForm.NecDesktopCrt, false, true, "NEC PC-88VA"),
        NecConsoleSkin.Pc8801Mc => new("NEC PC-8801MC CD", SKColor.Parse("#CBD5E1"), SKColor.Parse("#8592A6"), SKColor.Parse("#E11D48"), SKColor.Parse("#171B24"), SKColor.Parse("#FB7185"), SKColor.Parse("#0EA5E9"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#22C55E"), HardwareShellForm.NecDesktopCrt, false, true, "NEC PC-8801MC"),
        NecConsoleSkin.Pc8801GreenCrt => new("PC-88 Green CRT", SKColor.Parse("#1E2B22"), SKColor.Parse("#0D1510"), SKColor.Parse("#22C55E"), SKColor.Parse("#0A120D"), SKColor.Parse("#4ADE80"), SKColor.Parse("#166534"), SKColor.Parse("#DCFCE7"), SKColor.Parse("#22C55E"), HardwareShellForm.NecDesktopCrt, false, false, "PC-88 GREEN CRT"),
        NecConsoleSkin.Pc8801StormRuby => new("PC-88 STORM RUBY", SKColor.Parse("#240B14"), SKColor.Parse("#0D0307"), SKColor.Parse("#E11D48"), SKColor.Parse("#14060B"), SKColor.Parse("#FB7185"), SKColor.Parse("#00E5FF"), SKColor.Parse("#FFE4E6"), SKColor.Parse("#E11D48"), HardwareShellForm.StormAurora, true, true, "PC-88 STORM RUBY"),
        NecConsoleSkin.Pc8801StormOnyx => new("PC-88 STORM ONYX", SKColor.Parse("#161820"), SKColor.Parse("#07080C"), SKColor.Parse("#F97316"), SKColor.Parse("#0B0C12"), SKColor.Parse("#FB923C"), SKColor.Parse("#38BDF8"), SKColor.Parse("#FFF7ED"), SKColor.Parse("#F97316"), HardwareShellForm.StormAurora, false, true, "PC-88 STORM ONYX"),
        NecConsoleSkin.Pc9801Vm => new("NEC PC-9801VM", SKColor.Parse("#DFDDD4"), SKColor.Parse("#AAA79C"), SKColor.Parse("#475569"), SKColor.Parse("#181A20"), SKColor.Parse("#D97706"), SKColor.Parse("#2563EB"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#22C55E"), HardwareShellForm.NecDesktopCrt, false, false, "NEC PC-9801VM"),
        NecConsoleSkin.Pc9801AmberCrt => new("PC-98 Amber CRT", SKColor.Parse("#33291E"), SKColor.Parse("#18120B"), SKColor.Parse("#F59E0B"), SKColor.Parse("#140E07"), SKColor.Parse("#FBBF24"), SKColor.Parse("#92400E"), SKColor.Parse("#FEF3C7"), SKColor.Parse("#F59E0B"), HardwareShellForm.NecDesktopCrt, false, false, "NEC PC-9801 AMBER"),
        NecConsoleSkin.Pc9801GreenCrt => new("PC-98 Green CRT", SKColor.Parse("#1F2B23"), SKColor.Parse("#0D1510"), SKColor.Parse("#22C55E"), SKColor.Parse("#0A120D"), SKColor.Parse("#4ADE80"), SKColor.Parse("#166534"), SKColor.Parse("#DCFCE7"), SKColor.Parse("#22C55E"), HardwareShellForm.NecDesktopCrt, false, false, "NEC PC-9801 GREEN"),
        NecConsoleSkin.Pc9801Vx => new("NEC PC-9801VX", SKColor.Parse("#E6E3D8"), SKColor.Parse("#B2AEA0"), SKColor.Parse("#334155"), SKColor.Parse("#171A22"), SKColor.Parse("#EA580C"), SKColor.Parse("#0284C7"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#22C55E"), HardwareShellForm.NecDesktopCrt, false, false, "NEC PC-9801VX"),
        NecConsoleSkin.Pc9801Ux => new("NEC PC-9801UX", SKColor.Parse("#D8D5CB"), SKColor.Parse("#9F9B8E"), SKColor.Parse("#1E40AF"), SKColor.Parse("#151822"), SKColor.Parse("#3B82F6"), SKColor.Parse("#F59E0B"), SKColor.Parse("#EFF6FF"), SKColor.Parse("#22C55E"), HardwareShellForm.NecDesktopCrt, false, false, "NEC PC-9801UX"),
        NecConsoleSkin.Pc9801Rx => new("NEC PC-9801RX", SKColor.Parse("#32353E"), SKColor.Parse("#171920"), SKColor.Parse("#D97706"), SKColor.Parse("#12141A"), SKColor.Parse("#FBBF24"), SKColor.Parse("#64748B"), SKColor.Parse("#FEF3C7"), SKColor.Parse("#F59E0B"), HardwareShellForm.NecDesktopCrt, false, true, "NEC PC-9801RX"),
        NecConsoleSkin.Pc9801Dx => new("NEC PC-9801DX", SKColor.Parse("#272A34"), SKColor.Parse("#11131A"), SKColor.Parse("#0EA5E9"), SKColor.Parse("#10131C"), SKColor.Parse("#38BDF8"), SKColor.Parse("#F59E0B"), SKColor.Parse("#E0F2FE"), SKColor.Parse("#22C55E"), HardwareShellForm.NecDesktopCrt, false, true, "NEC PC-9801DX"),
        NecConsoleSkin.Pc9801DoPlus => new("NEC PC-98DO+", SKColor.Parse("#DDD9CE"), SKColor.Parse("#A19C8F"), SKColor.Parse("#B45309"), SKColor.Parse("#191612"), SKColor.Parse("#F59E0B"), SKColor.Parse("#E11D48"), SKColor.Parse("#FFFBEB"), SKColor.Parse("#22C55E"), HardwareShellForm.NecDesktopCrt, false, false, "NEC PC-98DO+"),
        NecConsoleSkin.Pc9801StormGold => new("PC-98 STORM GOLD", SKColor.Parse("#261E0D"), SKColor.Parse("#0E0A04"), SKColor.Parse("#F59E0B"), SKColor.Parse("#140F06"), SKColor.Parse("#FBBF24"), SKColor.Parse("#38BDF8"), SKColor.Parse("#FEF3C7"), SKColor.Parse("#F59E0B"), HardwareShellForm.StormAurora, true, true, "PC-98 STORM GOLD"),
        NecConsoleSkin.Pc9801StormCarbon => new("PC-98 STORM CARBON", SKColor.Parse("#181B22"), SKColor.Parse("#08090D"), SKColor.Parse("#FBBF24"), SKColor.Parse("#0D0F14"), SKColor.Parse("#F59E0B"), SKColor.Parse("#10B981"), SKColor.Parse("#FEF3C7"), SKColor.Parse("#22C55E"), HardwareShellForm.StormAurora, false, true, "PC-98 STORM CARBON"),
        NecConsoleSkin.Pc9821Ra => new("NEC PC-9821Ra", SKColor.Parse("#E5E7EB"), SKColor.Parse("#9CA3AF"), SKColor.Parse("#2563EB"), SKColor.Parse("#151924"), SKColor.Parse("#3B82F6"), SKColor.Parse("#1D4ED8"), SKColor.Parse("#EFF6FF"), SKColor.Parse("#38BDF8"), HardwareShellForm.NecDesktopCrt, false, true, "NEC PC-9821RA"),
        NecConsoleSkin.Pc9821Ap => new("NEC PC-9821Ap", SKColor.Parse("#E2E0D8"), SKColor.Parse("#AEAAA0"), SKColor.Parse("#1D4ED8"), SKColor.Parse("#151924"), SKColor.Parse("#60A5FA"), SKColor.Parse("#F59E0B"), SKColor.Parse("#EFF6FF"), SKColor.Parse("#22C55E"), HardwareShellForm.NecDesktopCrt, false, false, "NEC PC-9821AP"),
        NecConsoleSkin.Pc9821As => new("NEC PC-9821As", SKColor.Parse("#D6D9E0"), SKColor.Parse("#949BA8"), SKColor.Parse("#0284C7"), SKColor.Parse("#141923"), SKColor.Parse("#38BDF8"), SKColor.Parse("#475569"), SKColor.Parse("#E0F2FE"), SKColor.Parse("#38BDF8"), HardwareShellForm.NecDesktopCrt, false, true, "NEC PC-9821AS"),
        NecConsoleSkin.Pc9821Ce => new("NEC PC-9821Ce CanBe", SKColor.Parse("#282D3A"), SKColor.Parse("#11141C"), SKColor.Parse("#0EA5E9"), SKColor.Parse("#121722"), SKColor.Parse("#38BDF8"), SKColor.Parse("#EC4899"), SKColor.Parse("#E0F2FE"), SKColor.Parse("#22D3EE"), HardwareShellForm.NecDesktopCrt, false, true, "PC-9821 CANBE"),
        NecConsoleSkin.Pc9821Na => new("NEC PC-9821Na Note", SKColor.Parse("#303440"), SKColor.Parse("#151820"), SKColor.Parse("#6366F1"), SKColor.Parse("#11131B"), SKColor.Parse("#818CF8"), SKColor.Parse("#38BDF8"), SKColor.Parse("#E0E7FF"), SKColor.Parse("#38BDF8"), HardwareShellForm.NecDesktopCrt, false, true, "PC-9821NA NOTE"),
        NecConsoleSkin.Pc9821V13 => new("NEC PC-9821V13", SKColor.Parse("#EAECEF"), SKColor.Parse("#B0B6C2"), SKColor.Parse("#3B82F6"), SKColor.Parse("#181D29"), SKColor.Parse("#2563EB"), SKColor.Parse("#10B981"), SKColor.Parse("#EFF6FF"), SKColor.Parse("#22C55E"), HardwareShellForm.NecDesktopCrt, false, false, "NEC PC-9821V13"),
        NecConsoleSkin.Pc9821Valuestar => new("NEC PC-9821 ValueStar", SKColor.Parse("#DDE2EB"), SKColor.Parse("#9AA5B8"), SKColor.Parse("#0F766E"), SKColor.Parse("#141D22"), SKColor.Parse("#14B8A6"), SKColor.Parse("#2563EB"), SKColor.Parse("#F0FDFA"), SKColor.Parse("#14B8A6"), HardwareShellForm.NecDesktopCrt, false, true, "PC-9821 VALUESTAR"),
        NecConsoleSkin.Pc9821MatteBlack => new("PC-9821 Matte Black", SKColor.Parse("#1C1F26"), SKColor.Parse("#0A0C10"), SKColor.Parse("#3B82F6"), SKColor.Parse("#0F1218"), SKColor.Parse("#60A5FA"), SKColor.Parse("#64748B"), SKColor.Parse("#EFF6FF"), SKColor.Parse("#38BDF8"), HardwareShellForm.NecDesktopCrt, false, false, "PC-9821 BLACK"),
        NecConsoleSkin.Pc9821StormIce => new("PC-9821 STORM ICE", SKColor.Parse("#0E2034"), SKColor.Parse("#050B16"), SKColor.Parse("#38BDF8"), SKColor.Parse("#081220"), SKColor.Parse("#67E8F9"), SKColor.Parse("#3B82F6"), SKColor.Parse("#ECFEFF"), SKColor.Parse("#22D3EE"), HardwareShellForm.StormAurora, true, true, "PC-9821 STORM ICE"),
        NecConsoleSkin.Pc9821StormTitan => new("PC-9821 STORM TITAN", SKColor.Parse("#1B2230"), SKColor.Parse("#090C14"), SKColor.Parse("#60A5FA"), SKColor.Parse("#0D121C"), SKColor.Parse("#38BDF8"), SKColor.Parse("#F59E0B"), SKColor.Parse("#E0F2FE"), SKColor.Parse("#38BDF8"), HardwareShellForm.StormAurora, false, true, "PC-9821 STORM TITAN"),
        NecConsoleSkin.TrinitronCrt => new("NEC Trinitron CRT", SKColor.Parse("#27292F"), SKColor.Parse("#121419"), SKColor.Parse("#525866"), SKColor.Parse("#0E1015"), SKColor.Parse("#38BDF8"), SKColor.Parse("#94A3B8"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#22C55E"), HardwareShellForm.TrinitronCrt, false, true, "MULTI-SYNC TRINITRON"),
        _ => new("None", SKColors.Transparent, SKColors.Transparent, SKColor.Parse("#11131A"), SKColor.Parse("#11131A"), SKColor.Parse("#FF5500"), SKColor.Parse("#FF5500"), SKColors.White, SKColor.Parse("#FF5500"), HardwareShellForm.TurboGrafx16, false, false, "NEC"),
    };

    public static bool IsBezelActive(StormPlatform platform, GrafxAppSettings settings) =>
        !string.IsNullOrEmpty(settings.GetEffectiveImageBezelForPlatform(platform));

    public static bool IsSkinNone(StormPlatform platform, GrafxAppSettings settings) =>
        settings.GetEffectiveSkinForPlatform(platform) == NecConsoleSkin.None && !IsBezelActive(platform, settings);

    public static bool ShouldHideSkinForScreen(StormPlatform platform, GrafxAppSettings settings)
    {
        if (IsSkinNone(platform, settings)) return true;
        var sr = settings.GetOverlayProfileForPlatform(platform).ScreenRect;
        if (sr == null) return false;
        if (sr.ScreenPreset == 2) return true;
        if (!sr.HideSkinInFullscreen) return false;
        if (StormGrafxUiState.Instance.IsFullscreen) return true;
        if (sr.UseCustom && (sr.WidthFraction >= 0.94f || sr.HeightFraction >= 0.92f)) return true;
        return false;
    }

    public static ConsoleSkinPalette ResolvePalette(StormPlatform platform, GrafxAppSettings settings) =>
        GetPalette(settings.GetEffectiveSkinForPlatform(platform));

    /// <summary>
    /// Computes exact viewport rectangle inside container (width x height), honoring all 5 ScreenPresets
    /// and enforcing 4:3 CRT DAR with landscape/portrait framing when an artistic NEC bezel is active.
    /// </summary>
    public static Rect ComputeScreenViewport(
        double width,
        double height,
        int nativeW,
        int nativeH,
        StormPlatform platform,
        GrafxAppSettings settings)
    {
        var overlay = settings.GetOverlayProfileForPlatform(platform);
        var custom = overlay.ScreenRect;
        bool rotated = custom != null && (custom.RotationDeg == 90 || custom.RotationDeg == 270);
        string activeBezel = settings.GetEffectiveImageBezelForPlatform(platform);
        bool hasBezel = !string.IsNullOrEmpty(activeBezel);

        double srcW = Math.Max(1, rotated ? nativeH : nativeW);
        double srcH = Math.Max(1, rotated ? nativeW : nativeH);
        double aspect = hasBezel
            ? (rotated ? 3.0 / 4.0 : 4.0 / 3.0)
            : srcW / srcH;

        bool none = IsSkinNone(platform, settings);
        int preset = custom?.ScreenPreset ?? 1;
        if (none && preset == 0)
        {
            preset = 1;
        }
        else if (hasBezel && preset == 1 && (custom == null || !custom.UseCustom))
        {
            preset = 0;
        }

        var effectiveScaleMode = StormGrafxUiState.Instance.Emulator.ActiveScaleModeOverride ?? settings.ScaleMode;
        if (custom != null && (custom.UseCustom || preset == 4))
        {
            double boxW = Math.Max(80, width * Math.Clamp(custom.WidthFraction, 0.25f, 1.0f));
            double boxH = Math.Max(64, height * Math.Clamp(custom.HeightFraction, 0.20f, 1.0f));
            double cDrawW, cDrawH;
            if (effectiveScaleMode == GrafxScaleMode.StretchFill && !hasBezel)
            {
                cDrawW = boxW;
                cDrawH = boxH;
            }
            else if (effectiveScaleMode == GrafxScaleMode.IntegerPixelPerfect && !hasBezel)
            {
                int k = Math.Max(1, (int)Math.Floor(Math.Min(boxW / srcW, boxH / srcH)));
                cDrawW = Math.Min(boxW, srcW * k);
                cDrawH = Math.Min(boxH, srcH * k);
            }
            else
            {
                FitAspect(boxW, boxH, aspect, out cDrawW, out cDrawH);
            }
            double cx = width * Math.Clamp(custom.CenterX, 0.10f, 0.90f);
            double cy = height * Math.Clamp(custom.CenterY, 0.10f, 0.90f);
            double left = Math.Clamp(cx - cDrawW * 0.5, 0, Math.Max(0, width - cDrawW));
            double top = Math.Clamp(cy - cDrawH * 0.5, 0, Math.Max(0, height - cDrawH));
            return new Rect(Math.Round(left), Math.Round(top), Math.Round(cDrawW), Math.Round(cDrawH));
        }

        if (preset == 2)
        {
            return new Rect(0, 0, Math.Round(width), Math.Round(height));
        }

        if (preset == 1)
        {
            FitAspect(width, height, aspect, out double mW, out double mH);
            return new Rect(Math.Round((width - mW) * 0.5), Math.Round((height - mH) * 0.5), Math.Round(mW), Math.Round(mH));
        }

        if (preset == 3)
        {
            int k = Math.Max(1, (int)Math.Floor(Math.Min(width / srcW, height / srcH)));
            double pW = Math.Min(width, srcW * k);
            double pH = Math.Min(height, srcH * k);
            return new Rect(Math.Round((width - pW) * 0.5), Math.Round((height - pH) * 0.5), Math.Round(pW), Math.Round(pH));
        }

        if (hasBezel)
        {
            var entry = BezelCatalogService.Instance.FindBezel(activeBezel);
            bool portrait = height > width;
            if (portrait)
            {
                double topMarquee = Math.Clamp(height * 0.14, 68, 150);
                double sideRail = Math.Clamp(width * 0.05, 14, 34);
                double chin = Math.Clamp(height * 0.055, 34, 68);
                double deck = overlay.ShowControlsDeck ? Math.Clamp(height * 0.22, 118, 220) : 12;
                double aW = Math.Max(80, width - sideRail * 2);
                double aH = Math.Max(64, height - topMarquee - chin - deck);
                FitAspect(aW, aH, aspect, out double bW, out double bH);
                double bx = Math.Round((width - bW) * 0.5);
                double by = Math.Round(topMarquee + (aH - bH) * 0.5);
                return new Rect(bx, by, Math.Round(bW), Math.Round(bH));
            }
            else
            {
                double canvasW = Math.Max(320, entry?.CanvasW ?? 1280);
                double canvasH = Math.Max(240, entry?.CanvasH ?? 720);
                double cutTopRatio = Math.Clamp((entry?.CutTop ?? 10) / canvasH, 0.01, 0.16);
                double cutBotRatio = Math.Clamp((canvasH - (entry?.CutBottom ?? 710)) / canvasH, 0.01, 0.16);
                double wingRatio = Math.Clamp((entry?.CutLeft ?? 170) / canvasW, 0.06, 0.24);

                double padT = Math.Round(height * cutTopRatio);
                double deck = overlay.ShowControlsDeck ? Math.Clamp(height * 0.17, 68, 128) : 0;
                double padB = Math.Max(Math.Round(height * cutBotRatio), deck);
                double minSide = Math.Round(Math.Min(width * wingRatio, height * 0.22));
                double aW = Math.Max(80, width - minSide * 2);
                double aH = Math.Max(64, height - padT - padB);
                FitAspect(aW, aH, aspect, out double bW, out double bH);
                double bx = Math.Round((width - bW) * 0.5);
                double by = Math.Round(padT + (aH - bH) * 0.5);
                return new Rect(bx, by, Math.Round(bW), Math.Round(bH));
            }
        }

        double deckReserve = overlay.ShowControlsDeck ? Math.Clamp(height * 0.20, 76, 145) : 14;
        double padX = none ? 14 : Math.Clamp(width * 0.08, 28, 120);
        double padTop = none ? 12 : Math.Clamp(height * 0.055, 22, 54);
        double padBottom = none ? (overlay.ShowControlsDeck ? deckReserve : 12) : Math.Max(deckReserve, 46);

        double availW = Math.Max(80, width - padX * 2);
        double availH = Math.Max(64, height - padTop - padBottom);

        double drawW, drawH;
        if (effectiveScaleMode == GrafxScaleMode.StretchFill && none)
        {
            drawW = availW;
            drawH = availH;
        }
        else if (effectiveScaleMode == GrafxScaleMode.IntegerPixelPerfect)
        {
            int k = Math.Max(1, (int)Math.Floor(Math.Min(availW / srcW, availH / srcH)));
            drawW = Math.Min(availW, srcW * k);
            drawH = Math.Min(availH, srcH * k);
        }
        else
        {
            FitAspect(availW, availH, aspect, out drawW, out drawH);
        }

        double x = Math.Round((width - drawW) * 0.5);
        double y = Math.Round(padTop + (availH - drawH) * 0.5);
        return new Rect(x, y, Math.Round(drawW), Math.Round(drawH));
    }

    private static void FitAspect(double maxW, double maxH, double aspect, out double outW, out double outH)
    {
        if (maxW / maxH > aspect)
        {
            outH = maxH;
            outW = outH * aspect;
        }
        else
        {
            outW = maxW;
            outH = outW / aspect;
        }
    }

    public static WriteableBitmap RenderChassisBitmap(
        int width,
        int height,
        Rect screenRect,
        StormPlatform platform,
        ConsoleSkinPalette palette,
        bool nightDimming,
        string? imageBezelKey = null,
        int dimmingPercent = 100)
    {
        int w = Math.Max(64, width);
        int h = Math.Max(64, height);
        var wb = new WriteableBitmap(new PixelSize(w, h), new Vector(96, 96), PixelFormat.Bgra8888, AlphaFormat.Premul);

        using var locked = wb.Lock();
        var info = new SKImageInfo(w, h, SKColorType.Bgra8888, SKAlphaType.Premul);
        using var surface = SKSurface.Create(info, locked.Address, locked.RowBytes);
        var canvas = surface.Canvas;
        canvas.Clear(SKColors.Transparent);

        if (!string.IsNullOrEmpty(imageBezelKey))
        {
            var entry = BezelCatalogService.Instance.FindBezel(imageBezelKey);
            var bmp = BezelCatalogService.Instance.LoadBezelBitmap(imageBezelKey, isPortrait: h > w);
            if (bmp != null)
            {
                DrawArtisticBezel(canvas, w, h, screenRect, platform, bmp, entry, nightDimming, dimmingPercent, isPreview: false);
                canvas.Flush();
                return wb;
            }
        }

        DrawChassis(canvas, w, h, screenRect, platform, palette, nightDimming, isPreview: false);
        canvas.Flush();
        return wb;
    }

    public static WriteableBitmap RenderBezelPreviewBitmap(
        int width,
        int height,
        StormPlatform platform,
        BezelEntry? entry)
    {
        var wb = new WriteableBitmap(new PixelSize(width, height), new Vector(96, 96), PixelFormat.Bgra8888, AlphaFormat.Premul);
        using var locked = wb.Lock();
        var info = new SKImageInfo(width, height, SKColorType.Bgra8888, SKAlphaType.Premul);
        using var surface = SKSurface.Create(info, locked.Address, locked.RowBytes);
        var canvas = surface.Canvas;
        canvas.Clear(SKColor.Parse("#0B0D16"));

        if (entry == null)
        {
            using var nonePaint = new SKPaint { Color = SKColor.Parse("#334155"), Style = SKPaintStyle.Stroke, StrokeWidth = 2, IsAntialias = true };
            canvas.DrawRoundRect(new SKRoundRect(new SKRect(10, 10, width - 10, height - 10), 8), nonePaint);
            using var txtFont = new SKFont(SKTypeface.Default, 11f);
            using var txtPaint = new SKPaint { Color = SKColor.Parse("#E2E8F0"), IsAntialias = true };
            canvas.DrawText(GrafxLoc.T("SkinNoneUpper"), width * 0.5f, height * 0.54f, SKTextAlign.Center, txtFont, txtPaint);
            canvas.Flush();
            return wb;
        }

        var bmp = BezelCatalogService.Instance.LoadBezelBitmap(entry.Id);
        if (bmp != null)
        {
            FitAspect(width * 0.72, height * 0.88, 4.0 / 3.0, out double sw, out double sh);
            var screenRect = new Rect((width - sw) * 0.5, (height - sh) * 0.5, sw, sh);
            DrawArtisticBezel(canvas, width, height, screenRect, platform, bmp, entry, nightDimming: false, dimmingPercent: 100, isPreview: true);
        }

        canvas.Flush();
        return wb;
    }

    private static void DrawArtisticBezel(
        SKCanvas canvas,
        int w,
        int h,
        Rect screenRect,
        StormPlatform platform,
        SKBitmap bezelBmp,
        BezelEntry? entry,
        bool nightDimming,
        int dimmingPercent,
        bool isPreview)
    {
        using var img = SKImage.FromBitmap(bezelBmp);
        if (img == null) return;

        float bw = bezelBmp.Width;
        float bh = bezelBmp.Height;
        float cutL = Math.Clamp(entry?.CutLeft ?? (bw * 0.133f), 1f, bw * 0.45f);
        float cutT = Math.Clamp(entry?.CutTop ?? (bh * 0.014f), 0f, bh * 0.35f);
        float cutR = Math.Clamp(entry?.CutRight ?? (bw * 0.867f), cutL + 16f, bw - 1f);
        float cutB = Math.Clamp(entry?.CutBottom ?? (bh * 0.986f), cutT + 16f, bh);

        float sx = (float)screenRect.X;
        float sy = (float)screenRect.Y;
        float sw = (float)screenRect.Width;
        float sh = (float)screenRect.Height;

        var sampling = new SKSamplingOptions(SKFilterMode.Linear, SKMipmapMode.Linear);
        SKColor accent = SKColor.TryParse(entry?.AccentHex, out var parsedAccent) ? parsedAccent : SKColor.Parse("#38BDF8");

        if (w >= h)
        {
            // Landscape / Ultrawide: scale left & right artwork wings to hug screenRect cleanly without stretching
            float wingScale = sh / Math.Max(1f, cutB - cutT);
            float leftWingW = Math.Max(1f, cutL * wingScale);
            float rightWingW = Math.Max(1f, (bw - cutR) * wingScale);

            // Extend ultrawide outer edges smoothly using outer edge sample strips (no artwork distortion)
            float leftOuterStart = sx - leftWingW;
            if (leftOuterStart > 0f)
            {
                var leftEdgeSrc = new SKRect(0f, 0f, Math.Min(12f, cutL * 0.25f), bh);
                canvas.DrawImage(img, leftEdgeSrc, new SKRect(0f, 0f, leftOuterStart + 2f, h), sampling, null);
                using var edgeFade = new SKPaint
                {
                    Shader = SKShader.CreateLinearGradient(
                        new SKPoint(0f, 0f),
                        new SKPoint(leftOuterStart, 0f),
                        [new SKColor(6, 8, 15, 165), new SKColor(6, 8, 15, 0)],
                        null,
                        SKShaderTileMode.Clamp)
                };
                canvas.DrawRect(new SKRect(0f, 0f, leftOuterStart, h), edgeFade);
            }

            float rightOuterEnd = sx + sw + rightWingW;
            if (rightOuterEnd < w)
            {
                var rightEdgeSrc = new SKRect(Math.Max(cutR, bw - Math.Min(12f, (bw - cutR) * 0.25f)), 0f, bw, bh);
                canvas.DrawImage(img, rightEdgeSrc, new SKRect(rightOuterEnd - 2f, 0f, w, h), sampling, null);
                using var edgeFade = new SKPaint
                {
                    Shader = SKShader.CreateLinearGradient(
                        new SKPoint(rightOuterEnd, 0f),
                        new SKPoint(w, 0f),
                        [new SKColor(6, 8, 15, 0), new SKColor(6, 8, 15, 165)],
                        null,
                        SKShaderTileMode.Clamp)
                };
                canvas.DrawRect(new SKRect(rightOuterEnd, 0f, w, h), edgeFade);
            }

            // Left & right artwork wings hugging screenRect.Left / screenRect.Right
            if (sx > 0f)
            {
                float drawLeft = sx - leftWingW;
                float topPadDst = Math.Max(0f, sy - cutT * wingScale);
                float botPadDst = Math.Min(h, sy + sh + (bh - cutB) * wingScale);
                canvas.DrawImage(img, new SKRect(0f, 0f, cutL, bh), new SKRect(drawLeft, topPadDst, sx + 1f, botPadDst), sampling, null);
                if (topPadDst > 0f)
                {
                    canvas.DrawImage(img, new SKRect(0f, 0f, cutL, Math.Max(2f, cutT)), new SKRect(drawLeft, 0f, sx + 1f, topPadDst + 1f), sampling, null);
                }
                if (botPadDst < h)
                {
                    canvas.DrawImage(img, new SKRect(0f, Math.Min(bh - 2f, cutB), cutL, bh), new SKRect(drawLeft, botPadDst - 1f, sx + 1f, h), sampling, null);
                }
            }

            if (sx + sw < w)
            {
                float drawRight = sx + sw + rightWingW;
                float topPadDst = Math.Max(0f, sy - cutT * wingScale);
                float botPadDst = Math.Min(h, sy + sh + (bh - cutB) * wingScale);
                canvas.DrawImage(img, new SKRect(cutR, 0f, bw, bh), new SKRect(sx + sw - 1f, topPadDst, drawRight, botPadDst), sampling, null);
                if (topPadDst > 0f)
                {
                    canvas.DrawImage(img, new SKRect(cutR, 0f, bw, Math.Max(2f, cutT)), new SKRect(sx + sw - 1f, 0f, drawRight, topPadDst + 1f), sampling, null);
                }
                if (botPadDst < h)
                {
                    canvas.DrawImage(img, new SKRect(cutR, Math.Min(bh - 2f, cutB), bw, bh), new SKRect(sx + sw - 1f, botPadDst - 1f, drawRight, h), sampling, null);
                }
            }

            // Top & bottom frame bars spanning [sx .. sx + sw]
            if (sy > 0f)
            {
                canvas.DrawImage(img, new SKRect(cutL, 0f, cutR, Math.Max(2f, cutT)), new SKRect(sx - 1f, 0f, sx + sw + 1f, sy + 1f), sampling, null);
            }
            if (sy + sh < h)
            {
                canvas.DrawImage(img, new SKRect(cutL, Math.Min(bh - 2f, cutB), cutR, bh), new SKRect(sx - 1f, sy + sh - 1f, sx + sw + 1f, h), sampling, null);
            }
        }
        else if (entry != null && !string.IsNullOrEmpty(entry.PortraitFullPath) && bh > bw)
        {
            // Dedicated 1080x2400 portrait bezel asset: draw full-bleed GPU-clean frame around cutout
            canvas.DrawImage(img, new SKRect(0f, 0f, bw, bh), new SKRect(0f, 0f, w, h), sampling, null);
        }
        else
        {
            // Portrait / Tall window fallback from landscape bezel: Top marquee header + side trim rails + bottom console chin frame above button deck
            using var bgPaint = new SKPaint
            {
                Shader = SKShader.CreateLinearGradient(
                    new SKPoint(0f, 0f),
                    new SKPoint(0f, h),
                    [SKColor.Parse("#0B0E18"), SKColor.Parse("#06080F")],
                    null,
                    SKShaderTileMode.Clamp)
            };
            canvas.DrawRect(new SKRect(0f, 0f, w, h), bgPaint);

            // Top marquee header composed from left & right bezel wings
            float marqueeH = Math.Max(24f, sy - 6f);
            float halfW = w * 0.5f;
            canvas.DrawImage(img, new SKRect(0f, 0f, cutL, bh), new SKRect(0f, 0f, halfW, marqueeH), sampling, null);
            canvas.DrawImage(img, new SKRect(cutR, 0f, bw, bh), new SKRect(halfW, 0f, w, marqueeH), sampling, null);

            using var marqueeVignette = new SKPaint
            {
                Shader = SKShader.CreateLinearGradient(
                    new SKPoint(0f, marqueeH * 0.45f),
                    new SKPoint(0f, marqueeH),
                    [new SKColor(8, 10, 18, 20), new SKColor(8, 10, 18, 220)],
                    null,
                    SKShaderTileMode.Clamp)
            };
            canvas.DrawRect(new SKRect(0f, 0f, w, marqueeH), marqueeVignette);

            string titleText = entry?.Title ?? GrafxRomRecord.GetPlatformFullName(platform);
            using var mType = SKTypeface.FromFamilyName("Segoe UI", SKFontStyleWeight.Bold, SKFontStyleWidth.Normal, SKFontStyleSlant.Upright);
            using var mFont = new SKFont(mType, isPreview ? 7.5f : Math.Clamp(marqueeH * 0.19f, 11f, 17f));
            using var mPaint = new SKPaint { Color = SKColors.White, IsAntialias = true };
            canvas.DrawText(titleText, w * 0.5f, marqueeH - (isPreview ? 6f : 14f), SKTextAlign.Center, mFont, mPaint);

            // Side trim rails hugging screenRect
            float railSampleW = Math.Max(8f, Math.Min(cutL, 48f));
            if (sx > 0f)
            {
                canvas.DrawImage(img, new SKRect(cutL - railSampleW, cutT, cutL, cutB), new SKRect(0f, sy, sx + 1f, sy + sh), sampling, null);
            }
            if (sx + sw < w)
            {
                canvas.DrawImage(img, new SKRect(cutR, cutT, Math.Min(bw, cutR + railSampleW), cutB), new SKRect(sx + sw - 1f, sy, w, sy + sh), sampling, null);
            }

            // Bottom console chin frame directly below screenRect above button deck
            float chinH = isPreview ? 12f : Math.Clamp(h * 0.052f, 30f, 60f);
            float chinTop = sy + sh;
            float chinBot = Math.Min(h, chinTop + chinH);
            using var chinPaint = new SKPaint
            {
                Shader = SKShader.CreateLinearGradient(
                    new SKPoint(0f, chinTop),
                    new SKPoint(0f, chinBot),
                    [SKColor.Parse("#191E2D"), SKColor.Parse("#0B0E17")],
                    null,
                    SKShaderTileMode.Clamp)
            };
            canvas.DrawRect(new SKRect(0f, chinTop, w, chinBot), chinPaint);
            using var trimLine = new SKPaint { Color = accent.WithAlpha(210), StrokeWidth = isPreview ? 1.2f : 2.2f, IsAntialias = true };
            canvas.DrawLine(sx, chinTop + 1f, sx + sw, chinTop + 1f, trimLine);
            canvas.DrawLine(0f, chinBot - 1f, w, chinBot - 1f, trimLine);

            using var ledGlow = new SKPaint { Color = accent, IsAntialias = true };
            canvas.DrawCircle(sx + (isPreview ? 6f : 14f), (chinTop + chinBot) * 0.5f, isPreview ? 1.6f : 3.2f, ledGlow);
            using var chinFont = new SKFont(mType, isPreview ? 6.5f : 11f);
            using var chinTxt = new SKPaint { Color = SKColor.Parse("#CBD5E1"), IsAntialias = true };
            canvas.DrawText(GrafxRomRecord.GetPlatformFullName(platform), w * 0.5f, (chinTop + chinBot) * 0.5f + (isPreview ? 2.5f : 4f), SKTextAlign.Center, chinFont, chinTxt);
        }

        // Subtle inner bezel rim around screenRect
        var cutoutRect = new SKRect(sx, sy, sx + sw, sy + sh);
        using (var rimPaint = new SKPaint { Color = accent.WithAlpha(115), Style = SKPaintStyle.Stroke, StrokeWidth = isPreview ? 1.2f : 2.0f, IsAntialias = true })
        {
            var outerRim = cutoutRect;
            outerRim.Inflate(1f, 1f);
            canvas.DrawRect(outerRim, rimPaint);
        }

        // Brightness / Night dimming veil (30..100%)
        int clampedDim = Math.Clamp(dimmingPercent, 30, 100);
        int dimAlpha = (int)Math.Round((100 - clampedDim) * 2.55);
        if (nightDimming) dimAlpha = Math.Max(dimAlpha, 88);
        if (!isPreview && dimAlpha > 0)
        {
            using var dimPaint = new SKPaint { Color = new SKColor(4, 6, 12, (byte)Math.Clamp(dimAlpha, 0, 200)), IsAntialias = false };
            canvas.DrawRect(new SKRect(0, 0, w, h), dimPaint);
        }

        // Crisp screen cutout / preview mockup
        if (isPreview)
        {
            using var lcdFill = new SKPaint
            {
                Shader = SKShader.CreateLinearGradient(
                    new SKPoint(cutoutRect.Left, cutoutRect.Top),
                    new SKPoint(cutoutRect.Right, cutoutRect.Bottom),
                    [MixColor(accent, SKColor.Parse("#0F172A"), 0.72f), SKColor.Parse("#0B101E")],
                    null,
                    SKShaderTileMode.Clamp),
                IsAntialias = true
            };
            canvas.DrawRect(cutoutRect, lcdFill);
            using var dotFont = new SKFont(SKTypeface.Default, 8.2f);
            using var dotPaint = new SKPaint { Color = accent, IsAntialias = true };
            canvas.DrawText(GrafxRomRecord.GetPlatformShortLabel(platform), cutoutRect.MidX, cutoutRect.MidY + 3f, SKTextAlign.Center, dotFont, dotPaint);
        }
        else
        {
            using var clearPaint = new SKPaint { BlendMode = SKBlendMode.Clear, IsAntialias = false };
            canvas.DrawRect(cutoutRect, clearPaint);
        }
    }

    public static WriteableBitmap RenderPreviewBitmap(
        int width,
        int height,
        StormPlatform platform,
        ConsoleSkinPalette palette)
    {
        var wb = new WriteableBitmap(new PixelSize(width, height), new Vector(96, 96), PixelFormat.Bgra8888, AlphaFormat.Premul);
        using var locked = wb.Lock();
        var info = new SKImageInfo(width, height, SKColorType.Bgra8888, SKAlphaType.Premul);
        using var surface = SKSurface.Create(info, locked.Address, locked.RowBytes);
        var canvas = surface.Canvas;
        canvas.Clear(SKColor.Parse("#0B0D16"));

        bool isWide = palette.Form is HardwareShellForm.TurboGrafx16 or HardwareShellForm.TurboDuo or HardwareShellForm.NecDesktopCrt or HardwareShellForm.TrinitronCrt;
        double padX = isWide ? width * 0.14 : width * 0.20;
        double padY = height * 0.16;
        var screenRect = new Rect(padX, padY, width - padX * 2, height - padY * 2.3);
        DrawChassis(canvas, width, height, screenRect, platform, palette, nightDimming: false, isPreview: true);
        canvas.Flush();
        return wb;
    }

    private static void DrawChassis(
        SKCanvas canvas,
        int w,
        int h,
        Rect screenRect,
        StormPlatform platform,
        ConsoleSkinPalette p,
        bool nightDimming,
        bool isPreview)
    {
        if (p.DisplayName == "None")
        {
            if (isPreview)
            {
                using var nonePaint = new SKPaint { Color = SKColor.Parse("#334155"), Style = SKPaintStyle.Stroke, StrokeWidth = 2, IsAntialias = true };
                canvas.DrawRoundRect(new SKRoundRect(new SKRect(12, 12, w - 12, h - 12), 10), nonePaint);
                using var txtFont = new SKFont(SKTypeface.Default, 11.5f);
                using var txtPaint = new SKPaint { Color = SKColor.Parse("#E2E8F0"), IsAntialias = true };
                canvas.DrawText(GrafxLoc.T("SkinNoneUpper"), w * 0.5f, h * 0.54f, SKTextAlign.Center, txtFont, txtPaint);
            }
            return;
        }

        float sx = (float)screenRect.X;
        float sy = (float)screenRect.Y;
        float sw = (float)screenRect.Width;
        float sh = (float)screenRect.Height;

        float margin = isPreview ? 5f : 12f;
        float bezelPadX = isPreview ? 10f : Math.Clamp(sw * 0.075f, 18f, 48f);
        float bezelPadTop = isPreview ? 9f : Math.Clamp(sh * 0.07f, 14f, 34f);
        float bezelPadBottom = isPreview ? 13f : Math.Clamp(sh * 0.105f, 22f, 44f);

        float extraSide = p.Form switch
        {
            HardwareShellForm.TurboGrafx16 or HardwareShellForm.SuperGrafx => isPreview ? 11f : 34f,
            HardwareShellForm.TurboDuo or HardwareShellForm.Pcfx => isPreview ? 10f : 32f,
            HardwareShellForm.NecDesktopCrt or HardwareShellForm.TrinitronCrt => isPreview ? 9f : 28f,
            _ => isPreview ? 7f : 22f,
        };
        float shellLeft = Math.Max(margin, sx - bezelPadX - extraSide);
        float shellTop = Math.Max(margin, sy - bezelPadTop - (isPreview ? 5f : 16f));
        float shellRight = Math.Min(w - margin, sx + sw + bezelPadX + extraSide);
        float shellBottom = Math.Min(h - margin, sy + sh + bezelPadBottom + (isPreview ? 14f : 28f));

        float rTL = p.Form switch
        {
            HardwareShellForm.TurboDuo => 22f,
            HardwareShellForm.SuperGrafx => 10f,
            HardwareShellForm.NecDesktopCrt or HardwareShellForm.TrinitronCrt => 12f,
            _ => 16f,
        };
        float rTR = rTL;
        float rBL = p.Form == HardwareShellForm.TurboExpress ? 20f : rTL;
        float rBR = rBL;

        var shellRect = new SKRect(shellLeft, shellTop, shellRight, shellBottom);
        var shellRr = new SKRoundRect();
        shellRr.SetRectRadii(shellRect, [new SKPoint(rTL, rTL), new SKPoint(rTR, rTR), new SKPoint(rBR, rBR), new SKPoint(rBL, rBL)]);

        // 1. 3D Drop Shadow
        using (var shadowPaint = new SKPaint
        {
            Color = new SKColor(0, 0, 0, 155),
            MaskFilter = SKMaskFilter.CreateBlur(SKBlurStyle.Normal, isPreview ? 4f : 14f),
            IsAntialias = true
        })
        {
            var shRect = shellRect;
            shRect.Offset(0, isPreview ? 2.5f : 8f);
            var shRr = new SKRoundRect();
            shRr.SetRectRadii(shRect, [new SKPoint(rTL, rTL), new SKPoint(rTR, rTR), new SKPoint(rBR, rBR), new SKPoint(rBL, rBL)]);
            canvas.DrawRoundRect(shRr, shadowPaint);
        }

        // 2. Main 3D Shell Body
        using (var bodyPaint = new SKPaint
        {
            IsAntialias = true,
            Shader = SKShader.CreateLinearGradient(
                new SKPoint(shellLeft, shellTop),
                new SKPoint(shellRight, shellBottom),
                p.IsMetallic ? new SKColor[] { p.BodyTop, MixColor(p.BodyTop, SKColors.White, 0.20f), p.BodyBottom } : new SKColor[] { p.BodyTop, p.BodyBottom },
                null,
                SKShaderTileMode.Clamp)
        })
        {
            canvas.DrawRoundRect(shellRr, bodyPaint);
        }

        // 3. Optional Translucent HuC6280 / PCB Internals (e.g. PC Engine GT Carbon)
        if (p.IsTranslucent)
        {
            canvas.Save();
            canvas.ClipRoundRect(shellRr, SKClipOperation.Intersect, true);
            using var pcbFill = new SKPaint { Color = new SKColor(16, 78, 56, 65), IsAntialias = true };
            canvas.DrawRect(new SKRect(shellLeft + 6, shellTop + 6, shellRight - 6, shellBottom - 6), pcbFill);

            using var tracePaint = new SKPaint { Color = new SKColor(235, 198, 92, 80), Style = SKPaintStyle.Stroke, StrokeWidth = isPreview ? 0.9f : 1.5f, IsAntialias = true };
            float step = isPreview ? 12f : 24f;
            for (float tx = shellLeft + 10; tx < shellRight - 10; tx += step)
            {
                canvas.DrawLine(tx, shellTop + 5, tx + 6, shellTop + (isPreview ? 13 : 24), tracePaint);
                canvas.DrawCircle(tx + 6, shellTop + (isPreview ? 13 : 24), isPreview ? 1.2f : 2.2f, tracePaint);
            }
            using var chipPaint = new SKPaint { Color = new SKColor(15, 18, 24, 100), IsAntialias = true };
            float chipSz = isPreview ? 11f : 24f;
            canvas.DrawRoundRect(new SKRoundRect(new SKRect(shellLeft + 10, shellBottom - chipSz - 6, shellLeft + 10 + chipSz, shellBottom - 6), 2f), chipPaint);
            canvas.Restore();
        }

        // 4. Authentic NEC Form-Factor Hardware Accents
        DrawNecHardwareAccents(canvas, shellRect, p, isPreview);

        // 5. Outer 3D Bevel Rim
        using (var rimPaint = new SKPaint
        {
            Style = SKPaintStyle.Stroke,
            StrokeWidth = p.IsNeon ? 2.2f : 1.5f,
            IsAntialias = true,
            Color = p.IsNeon ? p.AccentColor : new SKColor(255, 255, 255, 110)
        })
        {
            var inset = shellRect;
            inset.Inflate(-1.5f, -1.5f);
            var inRr = new SKRoundRect();
            inRr.SetRectRadii(inset, [new SKPoint(rTL - 1, rTL - 1), new SKPoint(rTR - 1, rTR - 1), new SKPoint(rBR - 1, rBR - 1), new SKPoint(rBL - 1, rBL - 1)]);
            canvas.DrawRoundRect(inRr, rimPaint);
        }

        // 6. Recessed Screen Bezel
        var bezelRect = new SKRect(sx - bezelPadX, sy - bezelPadTop, sx + sw + bezelPadX, sy + sh + bezelPadBottom);
        var bezelRr = new SKRoundRect(bezelRect, 11f, 11f);
        using (var bezelPaint = new SKPaint { Color = p.BezelInner, IsAntialias = true })
        {
            canvas.DrawRoundRect(bezelRr, bezelPaint);
        }
        using (var bezelRim = new SKPaint
        {
            Color = p.IsNeon ? p.AccentColor : p.BezelOuter,
            Style = SKPaintStyle.Stroke,
            StrokeWidth = p.IsNeon || p.IsComputerCrt ? 2.0f : 1.5f,
            IsAntialias = true
        })
        {
            canvas.DrawRoundRect(bezelRr, bezelRim);
        }

        // 7. Power / Drive Activity LED
        float ledX = bezelRect.Left + (isPreview ? 6f : 14f);
        float ledY = bezelRect.Top + bezelRect.Height * 0.34f;
        SKColor ledCol = nightDimming ? p.PowerLedColor.WithAlpha(110) : p.PowerLedColor;

        using (var glowPaint = new SKPaint
        {
            Color = ledCol.WithAlpha(nightDimming ? (byte)55 : (byte)165),
            MaskFilter = SKMaskFilter.CreateBlur(SKBlurStyle.Normal, isPreview ? 2.5f : 6.5f),
            IsAntialias = true
        })
        {
            canvas.DrawCircle(ledX, ledY, isPreview ? 3.2f : 6.5f, glowPaint);
        }
        using (var ledCore = new SKPaint { Color = ledCol, IsAntialias = true })
        {
            canvas.DrawCircle(ledX, ledY, isPreview ? 1.6f : 3.1f, ledCore);
        }
        if (p.Form is HardwareShellForm.TurboDuo or HardwareShellForm.Pcfx or HardwareShellForm.NecDesktopCrt)
        {
            using var busyCore = new SKPaint { Color = p.AccentColor.WithAlpha(185), IsAntialias = true };
            canvas.DrawCircle(ledX, ledY + (isPreview ? 5.5f : 11f), isPreview ? 1.3f : 2.5f, busyCore);
        }

        // 8. Authentic NEC Branding inside bottom bezel
        float brandSize = isPreview ? 6.6f : Math.Clamp(bezelPadBottom * 0.42f, 10.5f, 15.5f);
        float brandY = bezelRect.Bottom - (isPreview ? 3.5f : bezelPadBottom * 0.28f);
        using (var brandTypeface = SKTypeface.FromFamilyName("Segoe UI", SKFontStyleWeight.Bold, SKFontStyleWidth.Normal, SKFontStyleSlant.Italic))
        using (var brandFont = new SKFont(brandTypeface, brandSize))
        using (var brandPaint = new SKPaint { Color = p.TextColor, IsAntialias = true })
        {
            canvas.DrawText(p.BrandTitle, bezelRect.MidX, brandY, SKTextAlign.Center, brandFont, brandPaint);
        }

        // 9. Recessed Viewport Cutout / Preview Screen Mockup
        var lcdRect = new SKRect(sx, sy, sx + sw, sy + sh);
        if (isPreview)
        {
            using var lcdFill = new SKPaint
            {
                Shader = SKShader.CreateLinearGradient(
                    new SKPoint(lcdRect.Left, lcdRect.Top),
                    new SKPoint(lcdRect.Right, lcdRect.Bottom),
                    [MixColor(p.AccentColor, SKColor.Parse("#0F172A"), 0.72f), SKColor.Parse("#0B101E")],
                    null,
                    SKShaderTileMode.Clamp),
                IsAntialias = true
            };
            canvas.DrawRect(lcdRect, lcdFill);
            using var dotFont = new SKFont(SKTypeface.Default, 8.2f);
            using var dotPaint = new SKPaint { Color = p.AccentColor, IsAntialias = true };
            canvas.DrawText(GrafxRomRecord.GetPlatformShortLabel(platform), lcdRect.MidX, lcdRect.MidY + 3f, SKTextAlign.Center, dotFont, dotPaint);
        }
        else
        {
            using var lcdCutout = new SKPaint { Color = SKColor.Parse("#05060A"), IsAntialias = false };
            canvas.DrawRect(lcdRect, lcdCutout);
        }

        // 10. Optional Night Dimming Veil
        if (nightDimming && !isPreview)
        {
            using var dimPaint = new SKPaint { Color = new SKColor(4, 6, 12, 105), IsAntialias = true };
            canvas.DrawRoundRect(shellRr, dimPaint);
        }
    }

    private static void DrawNecHardwareAccents(SKCanvas canvas, SKRect shellRect, ConsoleSkinPalette p, bool isPreview)
    {
        float left = shellRect.Left;
        float top = shellRect.Top;
        float right = shellRect.Right;
        float bottom = shellRect.Bottom;

        switch (p.Form)
        {
            case HardwareShellForm.TurboGrafx16:
            {
                // Top molded HuCard cooling louvers & orange trim line
                using var ribPaint = new SKPaint { Color = new SKColor(0, 0, 0, 110), StrokeWidth = isPreview ? 1.2f : 2.2f, IsAntialias = true };
                float ribStep = isPreview ? 4.5f : 8f;
                for (float x = left + 16; x < right - 16; x += ribStep)
                {
                    canvas.DrawLine(x, top + 3, x, top + (isPreview ? 7f : 14f), ribPaint);
                }
                using var stripe = new SKPaint { Color = p.AccentColor, StrokeWidth = isPreview ? 1.4f : 2.6f, IsAntialias = true };
                canvas.DrawLine(left + 12, bottom - (isPreview ? 4f : 8f), right - 12, bottom - (isPreview ? 4f : 8f), stripe);
                break;
            }
            case HardwareShellForm.PcEngine:
            case HardwareShellForm.CoreGrafx:
            {
                // Recessed top HuCard slot bar + signature accent band
                float slotW = (right - left) * 0.34f;
                using var slotPaint = new SKPaint { Color = new SKColor(0, 0, 0, 120), IsAntialias = true };
                canvas.DrawRoundRect(new SKRoundRect(new SKRect(shellRect.MidX - slotW * 0.5f, top + 2f, shellRect.MidX + slotW * 0.5f, top + (isPreview ? 5f : 9f)), 2f), slotPaint);
                using var band = new SKPaint { Color = p.AccentColor.WithAlpha(200), StrokeWidth = isPreview ? 1.2f : 2.4f, IsAntialias = true };
                canvas.DrawLine(left + 10, top + (isPreview ? 7f : 14f), left + (isPreview ? 26f : 56f), top + (isPreview ? 7f : 14f), band);
                break;
            }
            case HardwareShellForm.TurboDuo:
            {
                // CD-ROM2 circular lid silhouette + twin laser trim arcs
                using var ringPaint = new SKPaint { Color = p.AccentColor.WithAlpha(95), Style = SKPaintStyle.Stroke, StrokeWidth = isPreview ? 1.2f : 2.2f, IsAntialias = true };
                float r = isPreview ? 10f : 22f;
                canvas.DrawCircle(right - r - (isPreview ? 6f : 14f), bottom - r - (isPreview ? 4f : 10f), r, ringPaint);
                break;
            }
            case HardwareShellForm.SuperGrafx:
            {
                // Twin VDP angular cyber fin vents
                using var finPaint = new SKPaint { Color = p.AccentColor.WithAlpha(160), StrokeWidth = isPreview ? 1.2f : 2.2f, IsAntialias = true };
                float y0 = top + (isPreview ? 8f : 18f);
                for (int i = 0; i < 3; i++)
                {
                    float y = y0 + i * (isPreview ? 4f : 8f);
                    canvas.DrawLine(left + 4, y, left + (isPreview ? 10f : 22f), y - 2f, finPaint);
                    canvas.DrawLine(right - 4, y, right - (isPreview ? 10f : 22f), y - 2f, finPaint);
                }
                break;
            }
            case HardwareShellForm.TurboExpress:
            {
                // Diagonal speaker grille & TV tuner/volume dial ridge
                using var spPaint = new SKPaint { Color = new SKColor(0, 0, 0, 150), StrokeWidth = isPreview ? 1.4f : 2.6f, StrokeCap = SKStrokeCap.Round, IsAntialias = true };
                float spX = right - (isPreview ? 22f : 48f);
                float spY = bottom - (isPreview ? 9f : 20f);
                for (int i = 0; i < 5; i++)
                {
                    float ox = i * (isPreview ? 3.5f : 6.8f);
                    canvas.DrawLine(spX + ox, spY, spX + ox + (isPreview ? 2.5f : 5f), spY + (isPreview ? 5f : 10f), spPaint);
                }
                break;
            }
            case HardwareShellForm.Pcfx:
            {
                // Tower louvers + vertical disc slot bar on right edge
                using var slot = new SKPaint { Color = p.AccentColor.WithAlpha(185), IsAntialias = true };
                float sw = isPreview ? 3f : 6f;
                canvas.DrawRoundRect(new SKRoundRect(new SKRect(right - sw - (isPreview ? 4f : 10f), top + 14f, right - (isPreview ? 4f : 10f), bottom - 14f), 2f), slot);
                break;
            }
            case HardwareShellForm.NecDesktopCrt:
            {
                // 5.25"/3.5" Floppy drive bay slit at bottom-right + monitor grille lines at top
                float fddW = isPreview ? 24f : 56f;
                float fddH = isPreview ? 3.5f : 6.5f;
                float fddX = right - fddW - (isPreview ? 8f : 18f);
                float fddY = bottom - fddH - (isPreview ? 4f : 9f);
                using var fddPaint = new SKPaint { Color = new SKColor(15, 18, 24, 180), IsAntialias = true };
                canvas.DrawRoundRect(new SKRoundRect(new SKRect(fddX, fddY, fddX + fddW, fddY + fddH), 1.5f), fddPaint);
                using var latchPaint = new SKPaint { Color = p.AccentColor, IsAntialias = true };
                canvas.DrawRect(new SKRect(fddX + fddW * 0.42f, fddY - 1f, fddX + fddW * 0.58f, fddY + fddH + 1f), latchPaint);
                break;
            }
            case HardwareShellForm.TrinitronCrt:
            {
                // PVM tally bars and rack ears
                using var earPaint = new SKPaint { Color = p.SecondaryTrim.WithAlpha(160), IsAntialias = true };
                float earW = isPreview ? 4f : 9f;
                canvas.DrawRoundRect(new SKRoundRect(new SKRect(left + 3, top + 16, left + 3 + earW, bottom - 16), 2f), earPaint);
                canvas.DrawRoundRect(new SKRoundRect(new SKRect(right - 3 - earW, top + 16, right - 3, bottom - 16), 2f), earPaint);
                break;
            }
            case HardwareShellForm.StormAurora:
            {
                // Turbine neon corner brackets
                using var neonPaint = new SKPaint { Color = p.AccentColor, StrokeWidth = isPreview ? 1.8f : 3.2f, IsAntialias = true };
                float cl = isPreview ? 10f : 22f;
                canvas.DrawLine(left + 4, top + 4, left + 4 + cl, top + 4, neonPaint);
                canvas.DrawLine(left + 4, top + 4, left + 4, top + 4 + cl, neonPaint);
                canvas.DrawLine(right - 4 - cl, top + 4, right - 4, top + 4, neonPaint);
                canvas.DrawLine(right - 4, top + 4, right - 4, top + 4 + cl, neonPaint);
                break;
            }
        }
    }

    private static SKColor MixColor(SKColor a, SKColor b, float t) => new(
        (byte)(a.Red + (b.Red - a.Red) * t),
        (byte)(a.Green + (b.Green - a.Green) * t),
        (byte)(a.Blue + (b.Blue - a.Blue) * t),
        a.Alpha);
}
