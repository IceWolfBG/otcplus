package com.icewolf.otcplus.review;

/**
 * Duck interface implemented on {@code LevelChunkSection} by the decor section mixin.
 * Holds the cached list of decor-contributing blocks of that 16x16x16 section; cleared
 * whenever the section's block states change or the review config reloads.
 */
public interface DecorSectionHolder {
    Object otcplus$decorCache();
    void otcplus$setDecorCache(Object cache);
}