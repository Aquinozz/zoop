import type { CSSProperties } from 'react'

/**
 * Single-line truncation with ellipsis
 */
export function truncate(maxWidth?: number): CSSProperties {
  return {
    overflow: 'hidden',
    textOverflow: 'ellipsis',
    whiteSpace: 'nowrap',
    maxWidth: maxWidth ? maxWidth : '100%',
  }
}

/**
 * Multi-line truncation with -webkit-line-clamp
 */
export function lineClamp(lines: number): CSSProperties {
  return {
    display: '-webkit-box',
    WebkitLineClamp: lines,
    WebkitBoxOrient: 'vertical',
    overflow: 'hidden',
  }
}

/**
 * Allow text wrapping with hyphens
 */
export function wrapText(): CSSProperties {
  return {
    wordWrap: 'break-word',
    overflowWrap: 'break-word',
    hyphens: 'auto',
  }
}

/**
 * Prevent flex/grid items from overflowing their container
 */
export function preventOverflow(): CSSProperties {
  return {
    minWidth: 0,
    minHeight: 0,
    overflow: 'hidden',
  }
}

/**
 * Tooltip-style text for truncated content
 */
export function tooltipText(): CSSProperties {
  return {
    position: 'relative',
    cursor: 'help',
  }
}

/**
 * Long text container with proper wrapping and max-width
 */
export function longTextContainer(): CSSProperties {
  return {
    maxWidth: '100%',
    wordBreak: 'break-word',
    overflowWrap: 'break-word',
    hyphens: 'auto',
  }
}

/**
 * Flex item that shrinks properly
 */
export function flexShrinkItem(flex?: number): CSSProperties {
  return {
    flex: flex ?? '1 1 0%',
    minWidth: 0,
    minHeight: 0,
  }
}

/**
 * Grid item that doesn't overflow
 */
export function gridItem(): CSSProperties {
  return {
    minWidth: 0,
    minHeight: 0,
    overflow: 'hidden',
  }
}