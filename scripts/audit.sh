#!/usr/bin/env bash
# Local guardrails for RupeePulse. Exits 0 when every check passes, 1 otherwise.
set -u

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

if [ -n "${NO_COLOR:-}" ]; then
  GREEN=""
  RED=""
  DIM=""
  RESET=""
else
  GREEN=$'\033[32m'
  RED=$'\033[31m'
  DIM=$'\033[2m'
  RESET=$'\033[0m'
fi

PASS_COUNT=0
FAIL_COUNT=0
FINDINGS=""

add_finding() {
  FINDINGS="${FINDINGS}$1"$'\n'
}

row() {
  local name="$1" ok="$2" detail="$3" status color
  if [ "$ok" -eq 1 ]; then
    status="PASS"
    color="$GREEN"
    PASS_COUNT=$((PASS_COUNT + 1))
  else
    status="FAIL"
    color="$RED"
    FAIL_COUNT=$((FAIL_COUNT + 1))
  fi
  printf "%-32s ${color}%-6s${RESET} %s\n" "$name" "$status" "$detail"
}

# A uses-permission line grants the permission unless it is an explicit merge strip.
permission_granted() {
  local permission="$1" manifest="$2" line found=1
  while IFS= read -r line || [ -n "$line" ]; do
    case "$line" in
      *"android.permission.${permission}"*)
        case "$line" in
          *'tools:node="remove"'*) ;;
          *)
            printf '%s\n' "$line"
            found=0
            ;;
        esac
        ;;
    esac
  done < "$manifest"
  return "$found"
}

word() {
  printf '%s\n' "$1" | grep -Eiq "(^|[^A-Za-z0-9_])($2)([^A-Za-z0-9_]|$)"
}

is_monetary_float() {
  local rel="$1" line="$2"
  word "$line" 'Double|Float' || [[ "$line" == *'.toDouble()'* || "$line" == *'.toFloat()'* ]] || return 1
  # 0..1 drawing ratio of two Long cent values. The result is not an amount.
  [[ "$line" == *goalRingFraction* || "$line" == *'drawing ratio'* || "$line" == *'savedAmountCents.toFloat()'* ]] && return 1
  # Bitmap longest-edge scale, not money.
  [[ "$line" == *'MAX_EDGE.toFloat()'* || "$line" == *'longest.toFloat()'* ]] && return 1
  case "$rel" in
    *ShakeDetector.kt)
      word "$line" 'amount|cents|balance|lkr|rupee|budget|price|currency' && return 0
      return 1
      ;;
  esac
  return 0
}

is_placeholder_comment() {
  local line="$1" tail
  case "$line" in
    *"//"*)
      tail="${line#*//}"
      word "$tail" 'TODO|FIXME' && return 0
      ;;
  esac
  case "$line" in
    *"/*"*|*"<!--"*)
      word "$line" 'TODO|FIXME' && return 0
      ;;
  esac
  case "$line" in
    [[:space:]]*'*'*)
      case "$line" in
        *'*/'*) ;;
        *) word "$line" 'TODO|FIXME' && return 0 ;;
      esac
      ;;
  esac
  return 1
}

# file:line:text rows from one recursive grep. Missing matches are empty, not an error.
grep_hits() {
  grep -RInE "$@" || true
}

check_permissions() {
  local manifest="app/src/main/AndroidManifest.xml"
  local problems="" line granted name
  if [ ! -f "$manifest" ]; then
    add_finding "missing $manifest"
    row "Network & permissions" 0 "manifest not found"
    return
  fi
  internet_granted="$(permission_granted INTERNET "$manifest" || true)"
  if [ -z "$internet_granted" ]; then
    problems="${problems}INTERNET "
    add_finding "$manifest: android.permission.INTERNET must be granted for the daily NTB rate fetch"
  fi
  for name in ACCESS_NETWORK_STATE READ_SMS RECEIVE_SMS; do
    granted="$(permission_granted "$name" "$manifest" || true)"
    if [ -n "$granted" ]; then
      problems="${problems}${name} "
      while IFS= read -r line; do
        [ -n "$line" ] || continue
        add_finding "$manifest: granted android.permission.$name: $(printf '%s' "$line" | sed 's/^[[:space:]]*//')"
      done <<< "$granted"
    fi
  done
  if grep -q 'android:allowBackup="true"' "$manifest"; then
    problems="${problems}allowBackup "
    add_finding "$manifest: allowBackup must be false"
  fi
  if ! grep -q 'android:allowBackup="false"' "$manifest"; then
    problems="${problems}allowBackup "
    add_finding "$manifest: allowBackup=\"false\" is missing"
  fi
  if [ -n "$problems" ]; then
    row "Network & permissions" 0 "permission or backup problem: ${problems}"
  else
    row "Network & permissions" 1 "allowBackup=false; INTERNET granted; ACCESS_NETWORK_STATE stripped; SMS permissions absent"
  fi
}

split_hit() {
  local hit="$1"
  HIT_FILE="${hit%%:*}"
  local rest="${hit#*:}"
  HIT_NUM="${rest%%:*}"
  HIT_TEXT="${rest#*:}"
}

check_pure_kotlin() {
  local hit hits=0
  if [ ! -d app/src ]; then
    add_finding "missing app/src"
    row "Pure-Kotlin boundary" 0 "app/src not found"
    return
  fi
  while IFS= read -r hit; do
    [ -n "$hit" ] || continue
    split_hit "$hit"
    case "$HIT_FILE" in
      *core/parser/*|*core/domain/search/*) ;;
      *) continue ;;
    esac
    hits=$((hits + 1))
    add_finding "$HIT_FILE:$HIT_NUM: $(printf '%s' "$HIT_TEXT" | sed 's/^[[:space:]]*//')"
  done <<< "$(grep_hits --include='*.kt' --include='*.kts' --include='*.java' \
    '^[[:space:]]*import[[:space:]]+android(x)?[.]' app/src)"
  if [ "$hits" -eq 0 ]; then
    row "Pure-Kotlin boundary" 1 "no android or androidx imports in parser or search"
  else
    row "Pure-Kotlin boundary" 0 "$hits forbidden import(s) in parser or search"
  fi
}

check_precision() {
  local hit hits=0
  if [ ! -d app/src ]; then
    row "Financial precision" 0 "app/src not found"
    return
  fi
  while IFS= read -r hit; do
    [ -n "$hit" ] || continue
    split_hit "$hit"
    case "$HIT_FILE" in
      *"/core/"*) ;;
      *) continue ;;
    esac
    if is_monetary_float "$HIT_FILE" "$HIT_TEXT"; then
      hits=$((hits + 1))
      add_finding "$HIT_FILE:$HIT_NUM: $(printf '%s' "$HIT_TEXT" | sed 's/^[[:space:]]*//')"
    fi
  done <<< "$(grep_hits --include='*.kt' --include='*.kts' --include='*.java' \
    '(^|[^A-Za-z0-9_])(Double|Float)([^A-Za-z0-9_]|$)|[.]toDouble[(][)]|[.]toFloat[(][)]' app/src)"
  if [ "$hits" -eq 0 ]; then
    row "Financial precision" 1 "no monetary Double or Float in core/"
  else
    row "Financial precision" 0 "$hits monetary Double/Float hit(s) in core/"
  fi
}

check_placeholders() {
  local hit hits=0
  if [ ! -d app/src ]; then
    row "Placeholder comments" 0 "app/src not found"
    return
  fi
  while IFS= read -r hit; do
    [ -n "$hit" ] || continue
    split_hit "$hit"
    if is_placeholder_comment "$HIT_TEXT"; then
      hits=$((hits + 1))
      add_finding "$HIT_FILE:$HIT_NUM: $(printf '%s' "$HIT_TEXT" | sed 's/^[[:space:]]*//')"
    fi
  done <<< "$(grep_hits -i --include='*.kt' --include='*.kts' --include='*.java' --include='*.xml' \
    --include='*.json' --include='*.txt' --include='*.md' --include='*.properties' --include='*.pro' \
    '(^|[^A-Za-z0-9_])(TODO|FIXME)([^A-Za-z0-9_]|$)' app/src)"
  if [ "$hits" -eq 0 ]; then
    row "Placeholder comments" 1 "no TODO or FIXME comments under app/src/"
  else
    row "Placeholder comments" 0 "$hits TODO/FIXME comment(s) under app/src/"
  fi
}

printf "RupeePulse audit\n\n"
printf "%-32s ${DIM}%-6s${RESET} %s\n" "Check" "Status" "Detail"
printf "%-32s %-6s %s\n" "------------------------------" "------" "------"

check_permissions
check_pure_kotlin
check_precision
check_placeholders

if [ -n "$FINDINGS" ]; then
  printf "\n"
  printf '%s' "$FINDINGS" | while IFS= read -r line; do
    [ -n "$line" ] || continue
    printf "${RED}%s${RESET}\n" "$line"
  done
fi

printf "\n%s passed, %s failed\n" "$PASS_COUNT" "$FAIL_COUNT"
if [ "$FAIL_COUNT" -ne 0 ]; then
  exit 1
fi
exit 0
