#ifndef STORM_BIOS_HPP
#define STORM_BIOS_HPP

#include "storm_grafx_core.h"
#include <cstdint>
#include <string>
#include <vector>

namespace storm {

enum class BiosStatus {
    NotRequired,
    VerifiedReal,
    BuiltinCompatible,
    MissingRequired,
    OptionalMissing
};

struct BiosEntryReport {
    int platform = STORM_PLATFORM_NONE;
    std::string id;
    std::string expected_file;
    std::vector<std::string> aliases;
    std::vector<std::string> subdirs;
    std::string expected_md5;
    uint32_t expected_size = 0;
    bool required = false;
    bool has_builtin_fallback = false;
    std::string description;
    BiosStatus status = BiosStatus::NotRequired;
    std::string found_path;
    std::string found_md5;
    uint64_t found_size = 0;
};

struct PlatformBiosCheck {
    int platform = STORM_PLATFORM_NONE;
    std::string platform_name;
    bool launch_blocked = false;
    bool has_builtin_fallback = false;
    std::vector<BiosEntryReport> entries;
    std::string summary_message;
};

std::string compute_md5_hex(const uint8_t* data, size_t size);
bool compute_file_md5_hex(const std::string& path, std::string& out_md5, uint64_t& out_size);

PlatformBiosCheck inspect_platform_bios(int platform, const char* bios_dir);
std::string format_bios_report_json(const PlatformBiosCheck& check);

/* Helper to resolve first matching BIOS path for a specific logical BIOS key */
std::string resolve_bios_file(const char* bios_dir,
                              const std::vector<std::string>& subdirs,
                              const std::vector<std::string>& names);

} // namespace storm

#endif // STORM_BIOS_HPP
