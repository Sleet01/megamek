/*
 * Copyright (C) 2025-2026 The MegaMek Team. All Rights Reserved.
 *
 * This file is part of MegaMek.
 *
 * MegaMek is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License (GPL),
 * version 3 or (at your option) any later version,
 * as published by the Free Software Foundation.
 *
 * MegaMek is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty
 * of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * A copy of the GPL should have been included with this project;
 * if not, see <https://www.gnu.org/licenses/>.
 *
 * NOTICE: The MegaMek organization is a non-profit group of volunteers
 * creating free software for the BattleTech community.
 *
 * MechWarrior, BattleMech, `Mech and AeroTech are registered trademarks
 * of The Topps Company, Inc. All Rights Reserved.
 *
 * Catalyst Game Labs and the Catalyst Game Labs logo are trademarks of
 * InMediaRes Productions, LLC.
 *
 * MechWarrior Copyright Microsoft Corporation. MegaMek was created under
 * Microsoft's "Game Content Usage Rules"
 * <https://www.xbox.com/en-US/developers/rules> and it is not endorsed by or
 * affiliated with Microsoft.
 */

package megamek.common.units;

import megamek.common.enums.Gender;
import megamek.common.equipment.AmmoMounted;
import megamek.common.equipment.WeaponMounted;
import megamek.common.loaders.MekSummary;
import megamek.common.loaders.MekSummaryCache;
import megamek.testUtilities.MMTestUtilities;
import org.apache.commons.lang3.StringUtils;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.function.Function;
import java.lang.System;

import static java.lang.Thread.sleep;
import static megamek.common.units.ObscuredEntity.REDACTED;
import static org.junit.jupiter.api.Assertions.*;


class ObscuredEntityTest {
    private static MekSummaryCache cache;
    static final CharSequence REDACTED_SEQ = Character.toString(REDACTED);

    @BeforeAll
    static void beforeAll() {
        MekSummaryCache.rebuildUnitData(true);
        MekSummaryCache tempCache = MekSummaryCache.getInstance();
        while (tempCache.isLoading() && !tempCache.isInitialized()) {
            try {
                sleep(100);
            } catch (InterruptedException e) {
                System.out.println("Interrupted while reloading cache!");
                System.out.flush();
            }
        }
    }

    // Unfortunately we have to rebuild before _each test_ or we can encounter issues caused by concurrent
    // execution with caches in different states.  This only occurs when running multiple tests packages,
    // so is difficult to pin down.
    @BeforeEach
    void beforeEach() {
        cache = MekSummaryCache.getInstance(true);
    }

    @Test
    void hideCrewType() {
        Crew original = new Crew(CrewType.DUAL, "Baka and Test", 2, 4, 5, Gender.FEMALE, false, new HashMap<>());
        CrewType type = original.getCrewType();

        CrewType hidden = ObscuredEntity.hideCrewType(type, 12);
        assertEquals(type, hidden);

        hidden = ObscuredEntity.hideCrewType(type, 6);
        assertNotEquals(type, hidden);
        assertEquals(CrewType.TRIPOD, hidden);

        hidden = ObscuredEntity.hideCrewType(type, 0);
        assertNotEquals(type, hidden);
        assertEquals(CrewType.CREW, hidden);

        hidden = ObscuredEntity.hideCrewType(type, -6);
        assertNotEquals(type, hidden);
        assertEquals(CrewType.SINGLE, hidden);

        hidden = ObscuredEntity.hideCrewType(type, -12);
        assertNotEquals(type, hidden);
        assertEquals(CrewType.NONE, hidden);
    }

    @Test
    void hideBoolean() {
        // Switches value if level is < 0
        boolean original = false;
        boolean modified = ObscuredEntity.hideBoolean(original, 6);
        assertEquals(original, modified);

        modified = ObscuredEntity.hideBoolean(original, -6);
        assertNotEquals(original, modified);
    }

    @Test
    void hideMekRoleVariousLevels() {
        Mek archer = (Mek) MMTestUtilities.getEntityForUnitTesting("Archer ARC-2R", false);
        assertNotNull(archer);

        // With 0 intel, we don't know its role
        UnitRole original = UnitRole.MISSILE_BOAT;
        archer.setUnitRole(original);
        UnitRole low = ObscuredEntity.hideRole(archer, 0);
        assertEquals(UnitRole.UNDETERMINED, low);

        // With 6 intel, we can guess its role, but will likely guess wrong
        UnitRole medium = ObscuredEntity.hideRole(archer, 6);
        assertNotEquals(UnitRole.MISSILE_BOAT, medium);
        assertEquals(UnitRole.SNIPER, medium);

        // With high intel scores, we are much more likely to get it right
        UnitRole high = ObscuredEntity.hideRole(archer, 11);
        assertEquals(UnitRole.MISSILE_BOAT, high);

        // With negative scores, we're being fed misinformation
        UnitRole lowNegative = ObscuredEntity.hideRole(archer, -6);
        assertNotEquals(UnitRole.MISSILE_BOAT, lowNegative);
        assertEquals(UnitRole.INTERCEPTOR, lowNegative);

        // With larger negative scores, we are completely wrong
        UnitRole largeNegative = ObscuredEntity.hideRole(archer, -12);
        assertNotEquals(UnitRole.MISSILE_BOAT, largeNegative);
        assertEquals(UnitRole.NONE, largeNegative);
    }

    @Test
    void hideWeaponsAtlas() {
        Mek atlas = (Mek) MMTestUtilities.getEntityForUnitTesting("Atlas AS7-D", false);
        assertNotNull(atlas);

        int logisticsLevel = 12;
        List<WeaponMounted> original = new ArrayList<WeaponMounted>(atlas.getWeaponList());
        assertFalse(original.isEmpty());

        List<WeaponMounted> obscured = ObscuredEntity.hideWeapons(atlas, logisticsLevel);
        assertEquals(original, obscured);

        // Removes 1 real bin for every level below 12
        logisticsLevel = 6;
        obscured = ObscuredEntity.hideWeapons(atlas, logisticsLevel);
        assertNotEquals(original, obscured);
        assertEquals(1, obscured.size());

        // Adds one fake bin for every level below 0
        logisticsLevel = -12;
        obscured = ObscuredEntity.hideWeapons(atlas, logisticsLevel);
        assertNotEquals(original, obscured);
        assertEquals(12, obscured.size());

        // Confirm that the entity itself has not been modified
        assertEquals(original, atlas.getWeaponList());
    }

    @Test
    void hideAmmoArcher() {
        Mek archer = (Mek) MMTestUtilities.getEntityForUnitTesting("Archer ARC-2R", false);
        assertNotNull(archer);

        int logisticsLevel = 12;
        List<AmmoMounted> original = new ArrayList<AmmoMounted>(archer.getAmmo());
        assertFalse(original.isEmpty());

        List<AmmoMounted> obscured = ObscuredEntity.hideAmmo(archer, logisticsLevel);
        assertEquals(original, obscured);

        // Removes 1 real bin for every level below 12
        logisticsLevel = 6;
        obscured = ObscuredEntity.hideAmmo(archer, logisticsLevel);
        assertNotEquals(original, obscured);
        assertEquals(0, obscured.size());

        // Adds one fake bin for every level below 0
        logisticsLevel = -12;
        obscured = ObscuredEntity.hideAmmo(archer, logisticsLevel);
        assertNotEquals(original, obscured);
        assertEquals(12, obscured.size());

        // Confirm that the entity itself has not been modified
        assertEquals(original, archer.getAmmo());
    }

    @Test
    void hideEntityNameShortNameWolverine() {
        MekSummary wolverineLoaded = cache.getMek("Wolverine WVR-6R");
        if (wolverineLoaded == null) {
            String msg = String.format("MekSummary cache state: Initialized: %s, Loading: %s, count: %d",
                  cache.isInitialized(), cache.isLoading(), cache.getCacheCount());
            System.out.println(msg);
            System.out.flush();
            fail();
        }

        Mek wolverine = (Mek) wolverineLoaded.loadEntity();
        assertNotNull(wolverine);

        // Set up the function that will create a new name in case the level is too low.
        // With our pre-fetch at the start of this file, this should not be empty.
        Function<Integer, String> altShort = (level) -> {
            int length = wolverine.getShortName().length();
            MekSummary[] summaries = MekSummaryCache.getInstance(true).getAllMeks();
            MekSummary fakeEntity = summaries[(length * level * level) % summaries.length];
            return fakeEntity.loadEntity().getShortName();
        };

        // Start with max level
        int forcesLevel = 12;

        String previous = ObscuredEntity.hideEntityName(wolverine.getShortName(), forcesLevel, altShort);
        assertEquals(wolverine.getShortName(), previous);

        // Drop to level 6; half the string should be redacted
        forcesLevel = 6;
        String next = ObscuredEntity.hideEntityName(wolverine.getShortName(), forcesLevel, altShort);
        assertNotEquals(previous, next);
        assertTrue(StringUtils.countMatches(next, REDACTED_SEQ) > 1);
        previous = next;

        // Drop to level 0; entire string should be redacted
        forcesLevel = 0;
        next = ObscuredEntity.hideEntityName(wolverine.getShortName(), forcesLevel, altShort);
        assertNotEquals(previous, next);
        assertEquals(StringUtils.countMatches(next, REDACTED_SEQ), next.length());
        previous = next;

        // Drop to level -6 - result should be a partially-hidden _different_ unit name
        forcesLevel = -6;
        next = ObscuredEntity.hideEntityName(wolverine.getShortName(), forcesLevel, altShort);
        assertNotEquals(previous, next);
        assertTrue(StringUtils.countMatches(next, REDACTED_SEQ) > 1);
        previous = next;


        // Drop to level -12 - result should be a completely different unit name again
        forcesLevel = -12;
        next = ObscuredEntity.hideEntityName(wolverine.getShortName(), forcesLevel, altShort);
        assertNotEquals(previous, next);
        assertEquals(0, StringUtils.countMatches(next, REDACTED_SEQ));
    }

    @Test
    void hideEntityNameShortNameBasicCheck() {
        Mek archer = (Mek) MMTestUtilities.getEntityForUnitTesting("Archer ARC-2R", false);
        assertNotNull(archer);

        // Set up the function that will create a new name in case the level is too low.
        // With our pre-fetch at the start of this file, this should not be empty.
        Function<Integer, String> altShort = (level) -> {
            int length = archer.getShortName().length();
            MekSummary[] summaries = MekSummaryCache.getInstance(true).getAllMeks();
            MekSummary fakeEntity = summaries[(length * level * level) % summaries.length];
            return fakeEntity.loadEntity().getShortName();
        };

        // Start with max level
        int forcesLevel = 12;

        String previous = ObscuredEntity.hideEntityName(archer.getShortName(), forcesLevel, altShort);
        assertEquals(archer.getShortName(), previous);

        // Drop to level 6; half the string should be redacted
        forcesLevel = 6;
        String next = ObscuredEntity.hideEntityName(archer.getShortName(), forcesLevel, altShort);
        assertNotEquals(previous, next);
        assertTrue(StringUtils.countMatches(next, REDACTED_SEQ) > 1);
        previous = next;

        // Drop to level 0; entire string should be redacted
        forcesLevel = 0;
        next = ObscuredEntity.hideEntityName(archer.getShortName(), forcesLevel, altShort);
        assertNotEquals(previous, next);
        assertEquals(StringUtils.countMatches(next, REDACTED_SEQ), next.length());
        previous = next;

        // Drop to level -6 - result should be a partially-hidden _different_ unit name
        forcesLevel = -6;
        next = ObscuredEntity.hideEntityName(archer.getShortName(), forcesLevel, altShort);
        assertNotEquals(previous, next);
        assertTrue(StringUtils.countMatches(next, REDACTED_SEQ) > 1);
        previous = next;


        // Drop to level -12 - result should be a completely different unit name again
        forcesLevel = -12;
        next = ObscuredEntity.hideEntityName(archer.getShortName(), forcesLevel, altShort);
        assertNotEquals(previous, next);
        assertEquals(0, StringUtils.countMatches(next, REDACTED_SEQ));
    }

    @Test
    void chars2RedactedShortString() {
        String name = "ShortName";
        String expected = "Short████";

        String hiddenName = ObscuredEntity.chars2redacted(name, 5);
        assertEquals(expected, hiddenName);
    }

    @Test
    void chars2RedactedLongString() {
        String name = "Long Name With Many Parts";
        String expected = "Long Name ███████████████";

        String hiddenName = ObscuredEntity.chars2redacted(name, 10);
        assertEquals(expected, hiddenName);
    }
}
