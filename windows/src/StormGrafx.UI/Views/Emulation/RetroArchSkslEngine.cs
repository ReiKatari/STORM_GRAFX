// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Globalization;
using System.Text;
using System.Text.RegularExpressions;
using SkiaSharp;
using StormGrafx.Core.Configuration;
using StormGrafx.Core.Subsystems;

namespace StormGrafx.UI.Views.Emulation;

/// <summary>
/// Real GPU Multi-Pass RetroArch Shader Engine on SkiaSharp (SKRuntimeEffect / SkSL).
/// Supports dot.glsl, .glsl/.glslp, and .slang/.slangp presets with #pragma parameter uniforms,
/// #include resolution, LUT texture bindings, alias references, and per-pass ping-pong offscreen
/// SKSurface scaling (Nearest/Linear, 1x..5x/source/viewport).
/// </summary>
public sealed class RetroArchSkslEngine
{
    private static readonly Lazy<RetroArchSkslEngine> s_instance = new(() => new RetroArchSkslEngine());
    public static RetroArchSkslEngine Instance => s_instance.Value;

    private static readonly SKSamplingOptions s_nearestSampling = new(SKFilterMode.Nearest);
    private static readonly SKSamplingOptions s_linearSampling = new(SKFilterMode.Linear);

    private readonly object _cacheLock = new();
    private readonly Dictionary<string, CompiledPipeline> _pipelineCache = new(StringComparer.OrdinalIgnoreCase);
    private readonly Dictionary<string, SKImage?> _lutCache = new(StringComparer.OrdinalIgnoreCase);

    private RetroArchSkslEngine()
    {
    }

    public void InvalidateCache()
    {
        lock (_cacheLock)
        {
            foreach (var pipe in _pipelineCache.Values)
            {
                pipe.Dispose();
            }
            _pipelineCache.Clear();
        }
    }

    public bool RenderPreset(
        SKCanvas targetCanvas,
        GRContext? gr,
        SKImage origImage,
        int origW,
        int origH,
        int outW,
        int outH,
        SKRect dstRect,
        uint frameCount,
        string? shaderPath,
        IReadOnlyList<ShaderPassConfigRecord>? customPasses,
        IReadOnlyDictionary<string, float>? userParams)
    {
        if (gr == null) return false;

        string key = BuildCacheKey(shaderPath, customPasses);
        if (string.IsNullOrEmpty(key)) return false;

        CompiledPipeline? pipeline = GetOrCompilePipeline(key, shaderPath, customPasses);
        if (pipeline == null || pipeline.Passes.Count == 0 || !pipeline.AllCompiled)
        {
            return false;
        }

        var aliasImages = new Dictionary<string, (SKImage Image, int W, int H)>(StringComparer.OrdinalIgnoreCase);
        var tempDisposables = new List<SKImage>();

        SKImage currentSrc = origImage;
        int curW = origW;
        int curH = origH;

        try
        {
            int passCount = pipeline.Passes.Count;
            for (int i = 0; i < passCount; i++)
            {
                var compiledPass = pipeline.Passes[i];
                var spec = compiledPass.Spec;
                bool isLast = i == passCount - 1;

                ComputePassTargetSize(spec, curW, curH, origW, origH, outW, outH, isLast, out int passW, out int passH);
                var sampling = (spec.FilterLinear ?? false) ? s_linearSampling : s_nearestSampling;
                var tileMode = MapWrapMode(spec.WrapMode);

                SKSurface? offscreen = null;
                SKCanvas passCanvas;
                SKRect passRect;

                if (isLast)
                {
                    passCanvas = targetCanvas;
                    passRect = dstRect;
                }
                else
                {
                    offscreen = CreateGpuSurface(gr, passW, passH);
                    if (offscreen == null) return false;
                    passCanvas = offscreen.Canvas;
                    passRect = SKRect.Create(0, 0, passW, passH);
                    passCanvas.Clear(SKColors.Transparent);
                }

                try
                {
                    bool drawn = ExecutePass(
                        compiledPass,
                        pipeline.Preset,
                        passCanvas,
                        passRect,
                        currentSrc,
                        curW,
                        curH,
                        origImage,
                        origW,
                        origH,
                        passW,
                        passH,
                        outW,
                        outH,
                        frameCount,
                        sampling,
                        tileMode,
                        aliasImages,
                        userParams);

                    if (!drawn)
                    {
                        return false;
                    }

                    if (!isLast && offscreen != null)
                    {
                        var snap = offscreen.Snapshot();
                        if (snap == null) return false;
                        tempDisposables.Add(snap);
                        currentSrc = snap;
                        curW = passW;
                        curH = passH;
                        if (!string.IsNullOrWhiteSpace(spec.Alias))
                        {
                            aliasImages[spec.Alias] = (snap, passW, passH);
                        }
                    }
                }
                finally
                {
                    offscreen?.Dispose();
                }
            }

            return true;
        }
        finally
        {
            foreach (var img in tempDisposables)
            {
                img.Dispose();
            }
        }
    }

    private bool ExecutePass(
        CompiledPass pass,
        ResolvedShaderPreset preset,
        SKCanvas canvas,
        SKRect drawRect,
        SKImage srcImg,
        int srcW,
        int srcH,
        SKImage origImg,
        int origW,
        int origH,
        int passW,
        int passH,
        int finalW,
        int finalH,
        uint frameCount,
        SKSamplingOptions sampling,
        SKShaderTileMode tileMode,
        IReadOnlyDictionary<string, (SKImage Image, int W, int H)> aliases,
        IReadOnlyDictionary<string, float>? userParams)
    {
        if (pass.Effect == null) return false;

        var effect = pass.Effect;
        var disposableShaders = new List<SKShader>();

        try
        {
            var uniforms = new SKRuntimeEffectUniforms(effect);
            var children = new SKRuntimeEffectChildren(effect);

            TrySetUniform(uniforms, effect, "uSourceSize", new float[] { srcW, srcH, 1f / Math.Max(1, srcW), 1f / Math.Max(1, srcH) });
            TrySetUniform(uniforms, effect, "uOriginalSize", new float[] { origW, origH, 1f / Math.Max(1, origW), 1f / Math.Max(1, origH) });
            TrySetUniform(uniforms, effect, "uOutputSize", new float[] { passW, passH, 1f / Math.Max(1, passW), 1f / Math.Max(1, passH) });
            TrySetUniform(uniforms, effect, "uFinalViewportSize", new float[] { finalW, finalH, 1f / Math.Max(1, finalW), 1f / Math.Max(1, finalH) });

            uint modFrame = pass.Spec.FrameCountMod > 0 ? (frameCount % (uint)pass.Spec.FrameCountMod) : frameCount;
            TrySetUniform(uniforms, effect, "uFrameCount", (float)modFrame);
            TrySetUniform(uniforms, effect, "uFrameDirection", 1.0f);

            // Bind #pragma parameters
            foreach (var pDef in preset.Parameters)
            {
                float val = pDef.DefaultValue;
                if (userParams != null && userParams.TryGetValue(pDef.Name, out float userVal))
                {
                    val = Math.Clamp(userVal, pDef.MinValue, pDef.MaxValue);
                }
                TrySetUniform(uniforms, effect, pDef.Name, val);
            }

            // Bind samplers (Source, Original, Aliases, LUTs)
            foreach (string childName in effect.Children)
            {
                string samplerKey = childName.StartsWith("uTex_", StringComparison.Ordinal)
                    ? childName["uTex_".Length..]
                    : childName;

                SKImage? imgToBind = null;
                int bw = srcW, bh = srcH;
                var childSampling = sampling;
                var childTile = tileMode;

                if (string.Equals(samplerKey, "Source", StringComparison.OrdinalIgnoreCase)
                    || string.Equals(samplerKey, "Texture", StringComparison.OrdinalIgnoreCase))
                {
                    imgToBind = srcImg;
                    bw = srcW;
                    bh = srcH;
                }
                else if (string.Equals(samplerKey, "Original", StringComparison.OrdinalIgnoreCase)
                    || string.Equals(samplerKey, "OrigTexture", StringComparison.OrdinalIgnoreCase))
                {
                    imgToBind = origImg;
                    bw = origW;
                    bh = origH;
                }
                else if (aliases.TryGetValue(samplerKey, out var aliasEntry))
                {
                    imgToBind = aliasEntry.Image;
                    bw = aliasEntry.W;
                    bh = aliasEntry.H;
                }
                else
                {
                    var lutSpec = preset.Textures.FirstOrDefault(t => string.Equals(t.Name, samplerKey, StringComparison.OrdinalIgnoreCase));
                    if (lutSpec != null)
                    {
                        imgToBind = LoadLutImage(lutSpec.Path);
                        if (imgToBind != null)
                        {
                            bw = imgToBind.Width;
                            bh = imgToBind.Height;
                            childSampling = lutSpec.Linear ? s_linearSampling : s_nearestSampling;
                            childTile = MapWrapMode(lutSpec.WrapMode);
                        }
                    }
                }

                imgToBind ??= srcImg;
                var texShader = imgToBind.ToShader(childTile, childTile, childSampling);
                if (texShader == null)
                {
                    uniforms.Dispose();
                    children.Dispose();
                    return false;
                }
                disposableShaders.Add(texShader);
                children[childName] = texShader;
                TrySetUniform(uniforms, effect, $"uSize_{samplerKey}", new float[] { bw, bh, 1f / Math.Max(1, bw), 1f / Math.Max(1, bh) });
            }

            using var runtimeShader = effect.ToShader(uniforms, children);
            uniforms.Dispose();
            children.Dispose();
            if (runtimeShader == null) return false;

            using var paint = new SKPaint { Shader = runtimeShader };
            canvas.DrawRect(drawRect, paint);
            return true;
        }
        finally
        {
            foreach (var sh in disposableShaders)
            {
                sh.Dispose();
            }
        }
    }

    private SKImage? LoadLutImage(string path)
    {
        lock (_cacheLock)
        {
            if (_lutCache.TryGetValue(path, out var existing))
            {
                return existing;
            }
        }

        SKImage? loaded = null;
        try
        {
            using var bmp = SKBitmap.Decode(path);
            if (bmp != null)
            {
                loaded = SKImage.FromBitmap(bmp);
            }
        }
        catch
        {
        }

        lock (_cacheLock)
        {
            if (_lutCache.TryGetValue(path, out var existing))
            {
                loaded?.Dispose();
                return existing;
            }
            _lutCache[path] = loaded;
            return loaded;
        }
    }

    private CompiledPipeline? GetOrCompilePipeline(string key, string? shaderPath, IReadOnlyList<ShaderPassConfigRecord>? customPasses)
    {
        lock (_cacheLock)
        {
            if (_pipelineCache.TryGetValue(key, out var cached))
            {
                return cached;
            }
        }

        var resolved = RetroArchShaderCatalogService.Instance.ResolvePreset(shaderPath, customPasses);
        if (resolved == null || resolved.Passes.Count == 0)
        {
            return null;
        }

        var compiled = new CompiledPipeline(resolved);
        foreach (var pass in resolved.Passes)
        {
            string? sksl = RetroArchToSkslTranspiler.Transpile(pass.ResolvedSource, resolved.Textures);
            SKRuntimeEffect? eff = null;
            if (!string.IsNullOrEmpty(sksl))
            {
                eff = SKRuntimeEffect.CreateShader(sksl, out string err);
                if (eff == null)
                {
                    Console.Error.WriteLine($"[RetroArchSkslEngine] SkSL compile failed ({Path.GetFileName(pass.ShaderPath)}): {err}");
                }
            }
            compiled.Passes.Add(new CompiledPass(pass, eff));
        }

        lock (_cacheLock)
        {
            if (_pipelineCache.TryGetValue(key, out var existing))
            {
                compiled.Dispose();
                return existing;
            }
            _pipelineCache[key] = compiled;
            return compiled;
        }
    }

    private static string BuildCacheKey(string? shaderPath, IReadOnlyList<ShaderPassConfigRecord>? customPasses)
    {
        if (customPasses != null && customPasses.Count > 0)
        {
            var sb = new StringBuilder("custom:");
            foreach (var p in customPasses)
            {
                sb.Append(p.ShaderPath).Append('|').Append(p.FilterLinear).Append('|').Append(p.ScaleType).Append('|').Append(p.Scale.ToString("0.00", CultureInfo.InvariantCulture)).Append(';');
            }
            return sb.ToString();
        }
        return string.IsNullOrWhiteSpace(shaderPath) ? string.Empty : shaderPath.Trim();
    }

    private static void ComputePassTargetSize(
        ShaderPassSpec spec,
        int srcW,
        int srcH,
        int origW,
        int origH,
        int finalW,
        int finalH,
        bool isLast,
        out int outW,
        out int outH)
    {
        if (isLast)
        {
            outW = finalW;
            outH = finalH;
            return;
        }

        outW = spec.ScaleTypeX switch
        {
            "viewport" => (int)Math.Round(finalW * spec.ScaleX),
            "absolute" => (int)Math.Round(spec.ScaleX),
            _ => (int)Math.Round(srcW * spec.ScaleX),
        };
        outH = spec.ScaleTypeY switch
        {
            "viewport" => (int)Math.Round(finalH * spec.ScaleY),
            "absolute" => (int)Math.Round(spec.ScaleY),
            _ => (int)Math.Round(srcH * spec.ScaleY),
        };

        outW = Math.Clamp(outW, Math.Min(origW, 64), 3840);
        outH = Math.Clamp(outH, Math.Min(origH, 64), 2160);
    }

    private static SKShaderTileMode MapWrapMode(string wrapMode) => wrapMode switch
    {
        "repeat" => SKShaderTileMode.Repeat,
        "mirrored_repeat" => SKShaderTileMode.Mirror,
        _ => SKShaderTileMode.Clamp,
    };

    private static SKSurface? CreateGpuSurface(GRContext gr, int width, int height)
    {
        var bgraInfo = new SKImageInfo(width, height, SKColorType.Bgra8888, SKAlphaType.Premul);
        return SKSurface.Create(gr, false, bgraInfo)
            ?? SKSurface.Create(gr, false, new SKImageInfo(width, height, SKColorType.Rgba8888, SKAlphaType.Premul));
    }

    private static void TrySetUniform(SKRuntimeEffectUniforms uniforms, SKRuntimeEffect effect, string name, float value)
    {
        if (effect.Uniforms.Contains(name))
        {
            uniforms[name] = value;
        }
    }

    private static void TrySetUniform(SKRuntimeEffectUniforms uniforms, SKRuntimeEffect effect, string name, float[] values)
    {
        if (effect.Uniforms.Contains(name))
        {
            uniforms[name] = values;
        }
    }

    private sealed class CompiledPass(ShaderPassSpec spec, SKRuntimeEffect? effect) : IDisposable
    {
        public ShaderPassSpec Spec { get; } = spec;
        public SKRuntimeEffect? Effect { get; } = effect;
        public void Dispose() => Effect?.Dispose();
    }

    private sealed class CompiledPipeline(ResolvedShaderPreset preset) : IDisposable
    {
        public ResolvedShaderPreset Preset { get; } = preset;
        public List<CompiledPass> Passes { get; } = [];
        public bool AllCompiled => Passes.Count > 0 && Passes.All(p => p.Effect != null);
        public void Dispose()
        {
            foreach (var p in Passes) p.Dispose();
        }
    }
}

/// <summary>
/// Translates RetroArch .glsl (single-file VERTEX/FRAGMENT) and .slang (Vulkan #version 450)
/// shaders into SkiaSharp SkSL runtime shaders.
/// </summary>
internal static class RetroArchToSkslTranspiler
{
    private static readonly Regex s_pragmaStageRegex = new(@"^\s*#pragma\s+stage\s+(vertex|fragment)\s*$", RegexOptions.IgnoreCase | RegexOptions.Multiline);
    private static readonly Regex s_pragmaParamRegex = new(@"^\s*#pragma\s+parameter\s+([^\s""]+)\s+""[^""]*""\s+([+-]?(?:\d+\.?\d*|\.\d+)).*$", RegexOptions.Multiline);
    private static readonly Regex s_uboBlockRegex = new(@"(?:layout\s*\([^)]*\)\s*)?uniform\s+[A-Za-z_]\w*\s*\{([^}]*)\}\s*([A-Za-z_]\w*)?\s*;", RegexOptions.Singleline);
    private static readonly Regex s_samplerDeclRegex = new(@"(?:layout\s*\([^)]*\)\s*)?uniform\s+(?:[A-Za-z_]+\s+)*sampler2D\s+([A-Za-z_]\w*)\s*;", RegexOptions.Multiline);
    private static readonly Regex s_uniformDeclRegex = new(@"^\s*(?:layout\s*\([^)]*\)\s*)?uniform\s+(?:[A-Za-z_]+\s+)*(?:float|int|uint|bool|vec[234]|ivec[234]|mat[234]|float[234]|int[234])\s+([^;]+);\s*$", RegexOptions.Multiline);
    private static readonly Regex s_ioDeclRegex = new(@"^\s*(?:layout\s*\([^)]*\)\s*)?(?:in|out|attribute|varying|COMPAT_VARYING|COMPAT_ATTRIBUTE)\s+([^;]+);\s*$", RegexOptions.Multiline);
    private static readonly Regex s_pragmaLineRegex = new(@"^\s*#(?:version|extension|pragma).*$", RegexOptions.Multiline);
    private static readonly Regex s_precisionLineRegex = new(@"^\s*precision\s+[^;]+;\s*$", RegexOptions.Multiline);

    public static string? Transpile(string source, IReadOnlyList<ShaderTextureSpec> lutTextures)
    {
        if (string.IsNullOrWhiteSpace(source)) return null;

        // Collect #pragma parameter names
        var paramNames = new HashSet<string>(StringComparer.Ordinal);
        foreach (Match m in s_pragmaParamRegex.Matches(source))
        {
            string p = m.Groups[1].Value.Trim();
            if (Regex.IsMatch(p, @"^[A-Za-z_]\w*$"))
            {
                paramNames.Add(p);
            }
        }

        string vertRaw;
        string fragRaw;

        var stageMatches = s_pragmaStageRegex.Matches(source);
        if (stageMatches.Count > 0)
        {
            SplitByPragmaStage(source, stageMatches, out string shared, out string vPart, out string fPart);
            vertRaw = Preprocess(shared + "\n" + vPart, isFragment: false);
            fragRaw = Preprocess(shared + "\n" + fPart, isFragment: true);
        }
        else
        {
            vertRaw = Preprocess(source, isFragment: false);
            fragRaw = Preprocess(source, isFragment: true);
        }

        // Collect uniform block instance names (global, params, registers, ubo) and samplers
        var blockInstances = new HashSet<string>(StringComparer.Ordinal) { "global", "params", "registers", "ubo" };
        var samplers = new HashSet<string>(StringComparer.OrdinalIgnoreCase) { "Source" };
        foreach (var lut in lutTextures)
        {
            if (!string.IsNullOrWhiteSpace(lut.Name)) samplers.Add(lut.Name);
        }

        void ScanDecls(string text)
        {
            foreach (Match m in s_uboBlockRegex.Matches(text))
            {
                string inst = m.Groups[2].Value.Trim();
                if (!string.IsNullOrEmpty(inst)) blockInstances.Add(inst);
            }
            foreach (Match m in s_samplerDeclRegex.Matches(text))
            {
                string sName = m.Groups[1].Value.Trim();
                if (string.Equals(sName, "Texture", StringComparison.OrdinalIgnoreCase)) sName = "Source";
                samplers.Add(sName);
            }
        }
        ScanDecls(vertRaw);
        ScanDecls(fragRaw);

        // Parse varyings declared in vertex or fragment
        var varyings = new Dictionary<string, string>(StringComparer.Ordinal);
        bool texCoordIsVec4 = false;
        foreach (Match m in s_ioDeclRegex.Matches(vertRaw + "\n" + fragRaw))
        {
            string inner = m.Groups[1].Value.Trim();
            if (inner.Contains("TexCoord", StringComparison.Ordinal) && inner.Contains("vec4", StringComparison.Ordinal))
            {
                texCoordIsVec4 = true;
            }
            var parts = inner.Split([' ', '\t'], StringSplitOptions.RemoveEmptyEntries);
            if (parts.Length >= 2)
            {
                string type = MapType(parts[^2]);
                string varList = parts[^1];
                foreach (string rawName in varList.Split(','))
                {
                    string vName = rawName.Trim();
                    if (string.IsNullOrEmpty(vName) || vName is "Position" or "VertexCoord" or "COLOR" or "COL0" or "TexCoord" or "FragColor")
                        continue;
                    if (Regex.IsMatch(vName, @"^[A-Za-z_]\w*$"))
                    {
                        varyings[vName] = type;
                    }
                }
            }
        }

        // Strip declarations from vertex and fragment
        string CleanDecls(string text)
        {
            text = s_pragmaLineRegex.Replace(text, "");
            text = s_precisionLineRegex.Replace(text, "");
            text = s_uboBlockRegex.Replace(text, "");
            text = s_samplerDeclRegex.Replace(text, "");
            text = s_uniformDeclRegex.Replace(text, "");
            text = s_ioDeclRegex.Replace(text, "");
            return text;
        }

        string vertClean = CleanDecls(vertRaw);
        string fragClean = CleanDecls(fragRaw);

        // Extract vertex main body
        ExtractMainAndRest(vertClean, out _, out string vertMainBody);
        ExtractMainAndRest(fragClean, out string fragRest, out string fragMainBody);

        if (string.IsNullOrWhiteSpace(fragMainBody))
        {
            return null;
        }

        // Rewrite identifiers & types
        string Rewrite(string code)
        {
            code = RewriteBlockAndUniformRefs(code, blockInstances, paramNames);
            code = RewriteTextureCalls(code, samplers);
            code = MapTypes(code);
            return code;
        }

        string fragHelpersAndGlobals = Rewrite(fragRest);
        string vertBodySksl = Rewrite(vertMainBody);
        string fragBodySksl = Rewrite(fragMainBody);

        // Separate global declarations that depend on uniforms into __initGlobals()
        SplitDynamicGlobalInits(fragHelpersAndGlobals, out string staticGlobalsAndHelpers, out string dynamicInitStatements);

        // Clean vertex body: remove gl_Position / COL0 assignments and replace TexCoord
        vertBodySksl = Regex.Replace(vertBodySksl, @"gl_Position\s*=[^;]+;", "");
        vertBodySksl = Regex.Replace(vertBodySksl, @"\bCOL0\s*=[^;]+;", "");
        if (varyings.ContainsKey("vTexCoord"))
        {
            vertBodySksl = Regex.Replace(vertBodySksl, @"\bvTexCoord\s*=\s*TexCoord\s*;", "vTexCoord = __vTexCoordIn;");
        }
        string texCoordDecl = texCoordIsVec4
            ? "float4 TexCoord = float4(__vTexCoordIn, 0.0, 1.0);"
            : "float2 TexCoord = __vTexCoordIn;";

        // Clean fragment body: replace FragColor / gl_FragColor -> __fragColor and early return; -> return half4(__fragColor);
        fragBodySksl = Regex.Replace(fragBodySksl, @"\b(?:FragColor|gl_FragColor)\b", "__fragColor");
        fragBodySksl = Regex.Replace(fragBodySksl, @"\breturn\s*;", "return half4(__fragColor);");

        var sb = new StringBuilder();
        foreach (string sName in samplers)
        {
            sb.AppendLine($"uniform shader uTex_{sName};");
            sb.AppendLine($"uniform float4 uSize_{sName};");
        }
        sb.AppendLine("uniform float4 uSourceSize;");
        sb.AppendLine("uniform float4 uOriginalSize;");
        sb.AppendLine("uniform float4 uOutputSize;");
        sb.AppendLine("uniform float4 uFinalViewportSize;");
        sb.AppendLine("uniform float uFrameCount;");
        sb.AppendLine("uniform float uFrameDirection;");
        foreach (string pName in paramNames)
        {
            sb.AppendLine($"uniform float {pName};");
        }
        sb.AppendLine();

        foreach (var kv in varyings)
        {
            sb.AppendLine($"{kv.Value} {kv.Key};");
        }
        sb.AppendLine();

        foreach (string sName in samplers)
        {
            sb.AppendLine($"float4 __tex_{sName}(float2 uv) {{ return float4(uTex_{sName}.eval(uv * uSize_{sName}.xy)); }}");
        }
        sb.AppendLine();

        sb.AppendLine(staticGlobalsAndHelpers);
        sb.AppendLine();

        sb.AppendLine("void __initGlobals() {");
        if (!string.IsNullOrWhiteSpace(dynamicInitStatements))
        {
            sb.AppendLine(dynamicInitStatements);
        }
        sb.AppendLine("}");
        sb.AppendLine();

        sb.AppendLine("void __vertexStage(float2 __vTexCoordIn) {");
        sb.AppendLine(texCoordDecl);
        if (varyings.ContainsKey("vTexCoord") && !vertBodySksl.Contains("vTexCoord", StringComparison.Ordinal))
        {
            sb.AppendLine("vTexCoord = __vTexCoordIn;");
        }
        sb.AppendLine(vertBodySksl);
        sb.AppendLine("}");
        sb.AppendLine();

        sb.AppendLine("half4 main(float2 fragCoord) {");
        sb.AppendLine("    __initGlobals();");
        sb.AppendLine("    float2 __uv = fragCoord * uOutputSize.zw;");
        sb.AppendLine("    __vertexStage(__uv);");
        sb.AppendLine("    float4 __fragColor = float4(0.0, 0.0, 0.0, 1.0);");
        sb.AppendLine(fragBodySksl);
        sb.AppendLine("    return half4(__fragColor);");
        sb.AppendLine("}");

        return sb.ToString();
    }

    private static void SplitByPragmaStage(string src, MatchCollection matches, out string shared, out string vert, out string frag)
    {
        shared = src[..matches[0].Index];
        var vSb = new StringBuilder();
        var fSb = new StringBuilder();
        for (int i = 0; i < matches.Count; i++)
        {
            int start = matches[i].Index + matches[i].Length;
            int end = i + 1 < matches.Count ? matches[i + 1].Index : src.Length;
            string chunk = src[start..end];
            if (string.Equals(matches[i].Groups[1].Value, "vertex", StringComparison.OrdinalIgnoreCase))
                vSb.AppendLine(chunk);
            else
                fSb.AppendLine(chunk);
        }
        vert = vSb.ToString();
        frag = fSb.ToString();
    }

    private static string Preprocess(string text, bool isFragment)
    {
        var defines = new Dictionary<string, string>(StringComparer.Ordinal)
        {
            [isFragment ? "FRAGMENT" : "VERTEX"] = "1",
            ["PARAMETER_UNIFORM"] = "1",
            ["__VERSION__"] = "300",
            ["COMPAT_PRECISION"] = "",
            ["COMPAT_VARYING"] = isFragment ? "in" : "out",
            ["COMPAT_ATTRIBUTE"] = "in",
            ["COMPAT_TEXTURE"] = "texture",
        };
        var funcMacros = new Dictionary<string, (List<string> Args, string Body)>(StringComparer.Ordinal);

        // Join backslash line continuations
        text = Regex.Replace(text, @"\\\r?\n", " ");

        var outLines = new List<string>();
        var condStack = new Stack<(bool Active, bool BranchTaken)>();
        bool IsActive() => condStack.Count == 0 || condStack.All(c => c.Active);

        using var sr = new StringReader(text);
        string? line;
        while ((line = sr.ReadLine()) != null)
        {
            string trimmed = line.Trim();
            if (trimmed.StartsWith('#'))
            {
                if (trimmed.StartsWith("#ifdef ", StringComparison.Ordinal))
                {
                    string sym = trimmed[7..].Trim().Split(' ', '/')[0];
                    bool cond = defines.ContainsKey(sym);
                    condStack.Push((IsActive() && cond, cond));
                    continue;
                }
                if (trimmed.StartsWith("#ifndef ", StringComparison.Ordinal))
                {
                    string sym = trimmed[8..].Trim().Split(' ', '/')[0];
                    bool cond = !defines.ContainsKey(sym);
                    condStack.Push((IsActive() && cond, cond));
                    continue;
                }
                if (trimmed.StartsWith("#if ", StringComparison.Ordinal))
                {
                    bool cond = EvalIfExpr(trimmed[4..], defines);
                    condStack.Push((IsActive() && cond, cond));
                    continue;
                }
                if (trimmed.StartsWith("#elif ", StringComparison.Ordinal))
                {
                    if (condStack.Count > 0)
                    {
                        var top = condStack.Pop();
                        bool parentActive = IsActive();
                        bool cond = !top.BranchTaken && EvalIfExpr(trimmed[6..], defines);
                        condStack.Push((parentActive && cond, top.BranchTaken || cond));
                    }
                    continue;
                }
                if (trimmed.StartsWith("#else", StringComparison.Ordinal))
                {
                    if (condStack.Count > 0)
                    {
                        var top = condStack.Pop();
                        bool parentActive = IsActive();
                        bool cond = !top.BranchTaken;
                        condStack.Push((parentActive && cond, true));
                    }
                    continue;
                }
                if (trimmed.StartsWith("#endif", StringComparison.Ordinal))
                {
                    if (condStack.Count > 0) condStack.Pop();
                    continue;
                }

                if (!IsActive()) continue;

                if (trimmed.StartsWith("#define ", StringComparison.Ordinal))
                {
                    string rest = trimmed[8..].Trim();
                    int sp = rest.IndexOfAny([' ', '\t']);
                    int paren = rest.IndexOf('(');
                    if (paren > 0 && (sp < 0 || paren < sp))
                    {
                        int closeP = rest.IndexOf(')', paren);
                        if (closeP > paren)
                        {
                            string mName = rest[..paren].Trim();
                            var mArgs = rest[(paren + 1)..closeP].Split(',', StringSplitOptions.TrimEntries).ToList();
                            string mBody = rest[(closeP + 1)..].Trim();
                            funcMacros[mName] = (mArgs, mBody);
                        }
                    }
                    else
                    {
                        string mName = sp < 0 ? rest : rest[..sp].Trim();
                        string mVal = sp < 0 ? "1" : rest[(sp + 1)..].Trim();
                        if (mName is not ("COMPAT_VARYING" or "COMPAT_ATTRIBUTE" or "COMPAT_PRECISION" or "COMPAT_TEXTURE"))
                        {
                            defines[mName] = mVal;
                        }
                    }
                    continue;
                }
                if (trimmed.StartsWith("#undef ", StringComparison.Ordinal))
                {
                    string sym = trimmed[7..].Trim();
                    defines.Remove(sym);
                    funcMacros.Remove(sym);
                    continue;
                }
            }

            if (!IsActive()) continue;
            outLines.Add(line);
        }

        string joined = string.Join('\n', outLines);

        // Strip block and line comments before macro expansion
        joined = Regex.Replace(joined, @"/\*.*?\*/", "", RegexOptions.Singleline);
        joined = Regex.Replace(joined, @"//[^\n]*", "");

        // Expand function-like macros then object-like macros (up to 4 passes)
        for (int pass = 0; pass < 4; pass++)
        {
            bool changed = false;
            foreach (var fm in funcMacros)
            {
                string next = ExpandFunctionMacro(joined, fm.Key, fm.Value.Args, fm.Value.Body);
                if (!ReferenceEquals(next, joined) && !string.Equals(next, joined, StringComparison.Ordinal))
                {
                    joined = next;
                    changed = true;
                }
            }
            foreach (var om in defines)
            {
                if (om.Key is "FRAGMENT" or "VERTEX" or "PARAMETER_UNIFORM" or "__VERSION__" or "COMPAT_TEXTURE")
                    continue;
                if (string.IsNullOrEmpty(om.Value) || om.Key == om.Value) continue;
                string pattern = $@"\b{Regex.Escape(om.Key)}\b";
                if (Regex.IsMatch(joined, pattern))
                {
                    joined = Regex.Replace(joined, pattern, om.Value);
                    changed = true;
                }
            }
            if (!changed) break;
        }

        return joined;
    }

    private static bool EvalIfExpr(string expr, Dictionary<string, string> defines)
    {
        string clean = expr.Split("//")[0].Trim();
        if (clean.Contains("defined", StringComparison.Ordinal))
        {
            bool neg = clean.StartsWith('!');
            var m = Regex.Match(clean, @"defined\s*\(\s*([A-Za-z_]\w*)\s*\)");
            if (m.Success)
            {
                bool has = defines.ContainsKey(m.Groups[1].Value);
                return neg ? !has : has;
            }
        }
        if (clean.Contains("__VERSION__", StringComparison.Ordinal))
        {
            return true;
        }
        return defines.TryGetValue(clean, out string? v) && v != "0";
    }

    private static string ExpandFunctionMacro(string code, string name, List<string> paramNames, string body)
    {
        int searchFrom = 0;
        var sb = new StringBuilder();
        while (searchFrom < code.Length)
        {
            int idx = code.IndexOf(name, searchFrom, StringComparison.Ordinal);
            if (idx < 0)
            {
                sb.Append(code, searchFrom, code.Length - searchFrom);
                break;
            }
            bool leftOk = idx == 0 || !IsIdentChar(code[idx - 1]);
            int afterName = idx + name.Length;
            while (afterName < code.Length && char.IsWhiteSpace(code[afterName])) afterName++;
            if (!leftOk || afterName >= code.Length || code[afterName] != '(')
            {
                sb.Append(code, searchFrom, idx + name.Length - searchFrom);
                searchFrom = idx + name.Length;
                continue;
            }

            if (!TryReadBalancedArgs(code, afterName, out var args, out int endParen))
            {
                sb.Append(code, searchFrom, code.Length - searchFrom);
                break;
            }

            sb.Append(code, searchFrom, idx - searchFrom);
            string expanded = body;
            for (int i = 0; i < paramNames.Count && i < args.Count; i++)
            {
                expanded = Regex.Replace(expanded, $@"\b{Regex.Escape(paramNames[i])}\b", args[i].Trim());
            }
            sb.Append(expanded);
            searchFrom = endParen + 1;
        }
        return sb.Length == 0 ? code : sb.ToString();
    }

    private static void ExtractMainAndRest(string code, out string rest, out string mainBody)
    {
        var m = Regex.Match(code, @"\bvoid\s+main\s*\(\s*\)\s*\{");
        if (!m.Success)
        {
            rest = code;
            mainBody = string.Empty;
            return;
        }

        int openBrace = m.Index + m.Length - 1;
        int depth = 0;
        int closeBrace = -1;
        for (int i = openBrace; i < code.Length; i++)
        {
            if (code[i] == '{') depth++;
            else if (code[i] == '}')
            {
                depth--;
                if (depth == 0)
                {
                    closeBrace = i;
                    break;
                }
            }
        }
        if (closeBrace < 0)
        {
            rest = code;
            mainBody = string.Empty;
            return;
        }

        mainBody = code[(openBrace + 1)..closeBrace];
        rest = code[..m.Index] + "\n" + code[(closeBrace + 1)..];
    }

    private static string RewriteBlockAndUniformRefs(string code, HashSet<string> blockInstances, HashSet<string> paramNames)
    {
        foreach (string inst in blockInstances)
        {
            code = Regex.Replace(code, $@"\b{Regex.Escape(inst)}\.([A-Za-z_]\w*)", m =>
            {
                string field = m.Groups[1].Value;
                return field switch
                {
                    "SourceSize" or "TextureSize" or "InputSize" => "uSourceSize",
                    "OriginalSize" or "OrigTextureSize" or "OrigInputSize" => "uOriginalSize",
                    "OutputSize" => "uOutputSize",
                    "FinalViewportSize" => "uFinalViewportSize",
                    "FrameCount" => "uFrameCount",
                    "FrameDirection" => "uFrameDirection",
                    _ when field.EndsWith("Size", StringComparison.Ordinal) && field.Length > 4 => "uSize_" + field[..^4],
                    _ => field,
                };
            });
        }

        // Bare RetroArch GLSL uniforms
        code = Regex.Replace(code, @"(?<!\.)\b(?:TextureSize|InputSize|SourceSize)\b", "uSourceSize");
        code = Regex.Replace(code, @"(?<!\.)\b(?:OrigTextureSize|OrigInputSize|OriginalSize)\b", "uOriginalSize");
        code = Regex.Replace(code, @"(?<!\.)\bOutputSize\b", "uOutputSize");
        code = Regex.Replace(code, @"(?<!\.)\bFinalViewportSize\b", "uFinalViewportSize");
        code = Regex.Replace(code, @"(?<!\.)\bFrameCount\b", "uFrameCount");
        code = Regex.Replace(code, @"(?<!\.)\bFrameDirection\b", "uFrameDirection");
        _ = paramNames;
        return code;
    }

    private static string RewriteTextureCalls(string code, HashSet<string> samplers)
    {
        foreach (string fn in new[] { "textureLod", "texture2D", "COMPAT_TEXTURE", "tex2D", "texture" })
        {
            code = ReplaceTextureCall(code, fn, isTexelFetch: false, samplers);
        }
        code = ReplaceTextureCall(code, "texelFetch", isTexelFetch: true, samplers);
        return code;
    }

    private static string ReplaceTextureCall(string code, string fnName, bool isTexelFetch, HashSet<string> samplers)
    {
        int searchFrom = 0;
        var sb = new StringBuilder();
        while (searchFrom < code.Length)
        {
            int idx = code.IndexOf(fnName, searchFrom, StringComparison.Ordinal);
            if (idx < 0)
            {
                sb.Append(code, searchFrom, code.Length - searchFrom);
                break;
            }
            bool leftOk = idx == 0 || !IsIdentChar(code[idx - 1]);
            int afterName = idx + fnName.Length;
            while (afterName < code.Length && char.IsWhiteSpace(code[afterName])) afterName++;
            if (!leftOk || afterName >= code.Length || code[afterName] != '(')
            {
                sb.Append(code, searchFrom, idx + fnName.Length - searchFrom);
                searchFrom = idx + fnName.Length;
                continue;
            }
            if (!TryReadBalancedArgs(code, afterName, out var args, out int endParen) || args.Count < 2)
            {
                sb.Append(code, searchFrom, afterName - searchFrom);
                searchFrom = afterName;
                continue;
            }

            sb.Append(code, searchFrom, idx - searchFrom);
            string samp = args[0].Trim();
            if (string.Equals(samp, "Texture", StringComparison.OrdinalIgnoreCase)) samp = "Source";
            samplers.Add(samp);

            string coord = args[1].Trim();
            if (isTexelFetch)
            {
                sb.Append($"__tex_{samp}((float2({coord}) + float2(0.5)) * uSize_{samp}.zw)");
            }
            else
            {
                sb.Append($"__tex_{samp}({coord})");
            }
            searchFrom = endParen + 1;
        }
        return sb.Length == 0 ? code : sb.ToString();
    }

    private static string MapTypes(string code)
    {
        code = Regex.Replace(code, @"\bvec2\b", "float2");
        code = Regex.Replace(code, @"\bvec3\b", "float3");
        code = Regex.Replace(code, @"\bvec4\b", "float4");
        code = Regex.Replace(code, @"\bivec2\b", "int2");
        code = Regex.Replace(code, @"\bivec3\b", "int3");
        code = Regex.Replace(code, @"\bivec4\b", "int4");
        code = Regex.Replace(code, @"\buvec2\b", "int2");
        code = Regex.Replace(code, @"\buvec3\b", "int3");
        code = Regex.Replace(code, @"\buvec4\b", "int4");
        code = Regex.Replace(code, @"\bbvec2\b", "bool2");
        code = Regex.Replace(code, @"\bbvec3\b", "bool3");
        code = Regex.Replace(code, @"\bbvec4\b", "bool4");
        code = Regex.Replace(code, @"\bmat2\b", "float2x2");
        code = Regex.Replace(code, @"\bmat3\b", "float3x3");
        code = Regex.Replace(code, @"\bmat4\b", "float4x4");
        code = Regex.Replace(code, @"\buint\b", "int");
        code = Regex.Replace(code, @"\b(?:mediump|highp|lowp|COMPAT_PRECISION)\b\s*", "");
        return code;
    }

    private static string MapType(string glslType) => glslType switch
    {
        "vec2" => "float2",
        "vec3" => "float3",
        "vec4" => "float4",
        "ivec2" => "int2",
        "ivec3" => "int3",
        "ivec4" => "int4",
        "bvec2" => "bool2",
        "bvec3" => "bool3",
        "bvec4" => "bool4",
        "mat2" => "float2x2",
        "mat3" => "float3x3",
        "mat4" => "float4x4",
        "uint" => "int",
        _ => glslType,
    };

    private static void SplitDynamicGlobalInits(string code, out string staticCode, out string dynamicInits)
    {
        // Move top-level variable initializations referencing uniforms (uSourceSize, uOriginalSize, etc.) into __initGlobals()
        var outSb = new StringBuilder();
        var initSb = new StringBuilder();
        int braceDepth = 0;
        using var sr = new StringReader(code);
        string? line;
        while ((line = sr.ReadLine()) != null)
        {
            string trimmed = line.Trim();
            int delta = CountBraces(trimmed);
            if (braceDepth == 0 && delta == 0 && trimmed.EndsWith(';') && trimmed.Contains('=') && !trimmed.StartsWith("const ", StringComparison.Ordinal))
            {
                var m = Regex.Match(trimmed, @"^((?:float|int|bool|float[234]|int[234]|float[234]x[234])\s+)([A-Za-z_]\w*)\s*=\s*(.+);$");
                if (m.Success && (m.Groups[3].Value.Contains("uSourceSize", StringComparison.Ordinal)
                    || m.Groups[3].Value.Contains("uOriginalSize", StringComparison.Ordinal)
                    || m.Groups[3].Value.Contains("uOutputSize", StringComparison.Ordinal)
                    || m.Groups[3].Value.Contains("uFrameCount", StringComparison.Ordinal)))
                {
                    outSb.AppendLine($"{m.Groups[1].Value}{m.Groups[2].Value};");
                    initSb.AppendLine($"    {m.Groups[2].Value} = {m.Groups[3].Value};");
                    continue;
                }
            }
            outSb.AppendLine(line);
            braceDepth = Math.Max(0, braceDepth + delta);
        }
        staticCode = outSb.ToString();
        dynamicInits = initSb.ToString();
    }

    private static int CountBraces(string s)
    {
        int d = 0;
        foreach (char c in s)
        {
            if (c == '{') d++;
            else if (c == '}') d--;
        }
        return d;
    }

    private static bool TryReadBalancedArgs(string text, int openParenIndex, out List<string> args, out int closeParenIndex)
    {
        args = [];
        closeParenIndex = -1;
        int depth = 0;
        int argStart = openParenIndex + 1;
        for (int i = openParenIndex; i < text.Length; i++)
        {
            char c = text[i];
            if (c == '(') depth++;
            else if (c == ')')
            {
                depth--;
                if (depth == 0)
                {
                    string last = text[argStart..i];
                    if (!string.IsNullOrWhiteSpace(last) || args.Count > 0) args.Add(last);
                    closeParenIndex = i;
                    return true;
                }
            }
            else if (c == ',' && depth == 1)
            {
                args.Add(text[argStart..i]);
                argStart = i + 1;
            }
        }
        return false;
    }

    private static bool IsIdentChar(char c) => char.IsLetterOrDigit(c) || c == '_';
}
