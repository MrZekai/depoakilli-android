# Sourced by the verify-*.sh scripts (audit 2.0 v64 item 8).
# check_permission_allowlist <label> <aapt-permissions-file> <package> calls fail().
check_permission_allowlist() {
  local label="$1" perms="$2" package="$3"
  local list
  list="$(dirname "${BASH_SOURCE[0]}")/allowed-permissions.txt"
  local allowed required used name
  allowed="$(grep -Ev '^\s*(#|$)' "$list" | awk '{print $2}' | sed "s/\${applicationId}/$package/")"
  required="$(grep -E '^required ' "$list" | awk '{print $2}' | sed "s/\${applicationId}/$package/")"
  used="$(grep -oP "uses-permission(-sdk-23)?: name='\K[^']+" "$perms" | sort -u)"
  while IFS= read -r name; do
    [ -n "$name" ] || continue
    grep -Fxq "$name" <<<"$allowed" || fail "$label asks for a permission outside the allowlist: $name"
  done <<<"$used"
  while IFS= read -r name; do
    [ -n "$name" ] || continue
    grep -Fxq "$name" <<<"$used" || fail "$label is missing the required permission: $name"
  done <<<"$required"
}
