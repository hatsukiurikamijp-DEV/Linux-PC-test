#!/usr/bin/env bash
# Nhận diện chip/GPU Android và đề xuất chế độ đồ họa.
_gp() {
  command -v getprop >/dev/null 2>&1 || return 0
  getprop "$1" 2>/dev/null | tr 'A-Z' 'a-z'
}
urikami_detect() {
  local soc model plat hw egl vk text
  soc="$(_gp ro.soc.manufacturer)"
  model="$(_gp ro.soc.model)"
  plat="$(_gp ro.board.platform)"
  hw="$(_gp ro.hardware)"
  egl="$(_gp ro.hardware.egl)"
  vk="$(_gp ro.hardware.vulkan)"
  text="$soc $model $plat $hw $egl $vk"
  DEV_VENDOR=unknown
  case "$text" in
    *qualcomm*|*qti*|*qcom*|*snapdragon*|*adreno*) DEV_VENDOR=qualcomm ;;
    *mediatek*|*mtk*|*mt6*|*mt8*|*dimensity*) DEV_VENDOR=mediatek ;;
    *exynos*|*samsung*|*universal*|*s5e*|*xclipse*) DEV_VENDOR=exynos ;;
    *google*|*tensor*|*zuma*|*gs1*|*gs2*) DEV_VENDOR=tensor ;;
    *unisoc*|*spreadtrum*|*ums*|*sc9*) DEV_VENDOR=unisoc ;;
    *kirin*|*hisilicon*|*huawei*) DEV_VENDOR=kirin ;;
  esac
  DEV_GPU=unknown
  case "$egl $vk" in
    *adreno*) DEV_GPU=adreno ;;
    *mali*) DEV_GPU=mali ;;
    *powervr*|*img*) DEV_GPU=powervr ;;
    *xclipse*) DEV_GPU=xclipse ;;
  esac
  if [ "$DEV_GPU" = unknown ]; then
    case "$DEV_VENDOR" in
      qualcomm) DEV_GPU=adreno ;;
      mediatek|exynos|tensor|kirin|unisoc) DEV_GPU=mali ;;
    esac
  fi
  DEV_CORES="$(nproc 2>/dev/null || echo 4)"
  DEV_RAM_MB="$(awk '/MemTotal/{printf "%d",$2/1024}' /proc/meminfo 2>/dev/null || echo 0)"
  DEV_SDK="$(_gp ro.build.version.sdk)"
  REC_GPU_MODE=virgl
  DEV_NOTE="VirGL là mặc định; chế độ thực tế phụ thuộc driver."
  case "$DEV_GPU" in
    adreno) DEV_NOTE="Adreno: VirGL mặc định; Zink/Turnip là thử nghiệm riêng." ;;
    mali|xclipse) DEV_NOTE="Mali/Xclipse: dùng VirGL, chuyển software nếu lỗi." ;;
    powervr) REC_GPU_MODE=software; DEV_NOTE="PowerVR: software có thể ổn định hơn." ;;
  esac
}
if [ "${BASH_SOURCE[0]}" = "$0" ]; then
  urikami_detect
  for k in DEV_VENDOR DEV_GPU DEV_CORES DEV_RAM_MB DEV_SDK REC_GPU_MODE DEV_NOTE; do
    printf '%s=%q\n' "$k" "${!k}"
  done
fi
