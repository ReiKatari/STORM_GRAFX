#include "storm_internal.hpp"
#include <cctype>
#include <cstdlib>

namespace storm {

namespace {

std::string trim_upper(const std::string& s) {
    size_t a = 0;
    while (a < s.size() && std::isspace(static_cast<unsigned char>(s[a]))) ++a;
    size_t b = s.size();
    while (b > a && std::isspace(static_cast<unsigned char>(s[b - 1]))) --b;
    std::string out;
    out.reserve(b - a);
    for (size_t i = a; i < b; ++i) {
        out.push_back(static_cast<char>(std::toupper(static_cast<unsigned char>(s[i]))));
    }
    return out;
}

bool is_hex_str(const std::string& s) {
    if (s.empty()) return false;
    for (char c : s) {
        if (!std::isxdigit(static_cast<unsigned char>(c))) return false;
    }
    return true;
}

} // namespace

std::vector<NormalizedCheatLine> parse_and_normalize_cheat_lines(const char* raw_code, int /*platform*/) {
    std::vector<NormalizedCheatLine> out;
    if (!raw_code) return out;

    std::string cur;
    auto flush = [&]() {
        std::string line = trim_upper(cur);
        cur.clear();
        if (line.empty()) return;

        std::string compact;
        compact.reserve(line.size());
        for (char c : line) {
            if (!std::isspace(static_cast<unsigned char>(c))) compact.push_back(c);
        }

        NormalizedCheatLine item;
        item.code = line;

        /* Raw format: ADDR:VAL or ADDR=VAL (e.g., 1F0A:63 or 001F0A=FF) */
        auto colon = compact.find(':');
        if (colon == std::string::npos) colon = compact.find('=');
        if (colon != std::string::npos) {
            std::string lhs = compact.substr(0, colon);
            std::string rhs = compact.substr(colon + 1);
            if (is_hex_str(lhs) && is_hex_str(rhs)) {
                item.format = 1;
                item.addr = static_cast<uint32_t>(std::strtoul(lhs.c_str(), nullptr, 16));
                item.val = static_cast<uint32_t>(std::strtoul(rhs.c_str(), nullptr, 16));
                out.push_back(std::move(item));
                return;
            }
        }

        /* RetroArch / Beetle PCE / PC-FX style: XXXXXX+YY or XXXXXX:YY */
        auto plus = compact.find('+');
        if (plus != std::string::npos) {
            std::string lhs = compact.substr(0, plus);
            std::string rhs = compact.substr(plus + 1);
            if (is_hex_str(lhs) && is_hex_str(rhs)) {
                item.format = 2;
                item.addr = static_cast<uint32_t>(std::strtoul(lhs.c_str(), nullptr, 16));
                item.val = static_cast<uint32_t>(std::strtoul(rhs.c_str(), nullptr, 16));
                out.push_back(std::move(item));
                return;
            }
        }

        /* Fallback: pass raw code string through to core backend */
        out.push_back(std::move(item));
    };

    for (const char* p = raw_code; *p; ++p) {
        if (*p == '\n' || *p == '\r' || *p == ';' || *p == ',') {
            flush();
        } else {
            cur.push_back(*p);
        }
    }
    flush();
    return out;
}

} // namespace storm
