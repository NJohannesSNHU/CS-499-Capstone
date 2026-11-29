
package com.example.nathanjohannesapp;

import android.content.Context;

import java.util.List;

/**
 * CS 499 - Enhancement Three: Databases
 *
 * Provides user-specific access to persistent inventory
 * records while maintaining the existing data source interface.
 */
public class InventoryRepository
        implements InventoryDataSource {

    private final DatabaseHelper db;
    private final int userId;

    public InventoryRepository(
            Context context,
            int userId) {

        if (userId <= 0) {

            throw new IllegalArgumentException(
                    "A valid user ID is required."
            );
        }

        this.userId = userId;

        db = new DatabaseHelper(
                context.getApplicationContext()
        );
    }

    // Retrieve inventory belonging to the current user.
    @Override
    public List<InventoryItem> getAllItems() {

        return db.getAllItems(userId);
    }

    // Add an item for the current user.
    @Override
    public boolean addItem(
            String name,
            int quantity) {

        return db.insertItem(
                userId,
                name,
                quantity
        );
    }

    // Update an item belonging to the current user.
    @Override
    public boolean updateQuantity(
            int id,
            int quantity) {

        return db.updateItem(
                userId,
                id,
                quantity
        ) > 0;
    }

    // Delete an item belonging to the current user.
    @Override
    public boolean deleteItem(int id) {

        return db.deleteItem(
                userId,
                id
        ) > 0;
    }

    // Use an indexed SQL query instead of a linear search.
    @Override
    public InventoryItem findItemByName(String name) {

        return db.findItemByName(
                userId,
                name
        );
    }
}
