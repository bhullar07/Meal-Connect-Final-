package com.example.mealconnect.ui.login;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mealconnect.ClientInfoActivity;
import com.example.mealconnect.R;
import com.example.mealconnect.data.ClientRepository;
import com.example.mealconnect.data.local.ClientEntity;
import com.example.mealconnect.data.model.CheckInEvent;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

public class ClientListActivity extends AppCompatActivity {

    private ClientRepository repository;
    private ClientListAdapter adapter;

    private EditText etFilterRestriction;
    private EditText etSearchQuery;
    private Button btnApplyFilter, btnClearFilter;

    // Date Picker Components
    private TextView tvCurrentDate;
    private Button btnPickDate;
    private Calendar currentViewDate;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_client_list);

        repository = new ClientRepository(this);
        currentViewDate = Calendar.getInstance(); // Default to Today

        RecyclerView rv = findViewById(R.id.recyclerClients);
        rv.setLayoutManager(new LinearLayoutManager(this));

        adapter = new ClientListAdapter(this::openClientInfo);
        rv.setAdapter(adapter);

        // UI Bindings
        etFilterRestriction = findViewById(R.id.etFilterRestriction);
        etSearchQuery = findViewById(R.id.etSearchQuery);
        btnApplyFilter = findViewById(R.id.btnApplyFilter);
        btnClearFilter = findViewById(R.id.btnClearFilter);

        tvCurrentDate = findViewById(R.id.tvCurrentDate);
        btnPickDate = findViewById(R.id.btnPickDate);

        // Initial Loads
        updateDateLabel();
        observeAllClients();
        observeCheckInsForDate(currentViewDate);

        // Set Toolbar as Action Bar
        androidx.appcompat.widget.Toolbar toolbar = findViewById(R.id.toolbar);
        if (toolbar != null) {
            setSupportActionBar(toolbar);
            if (getSupportActionBar() != null) {
                getSupportActionBar().setDisplayHomeAsUpEnabled(true);
                getSupportActionBar().setTitle("Client List");
            }
        }

        // Handle hardware back button
        getOnBackPressedDispatcher().addCallback(this, new androidx.activity.OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                finish(); // Go back to previous screen
            }
        });

        // --- Listeners ---

        btnPickDate.setOnClickListener(v -> showDatePicker());

        etSearchQuery.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                String query = s.toString().trim();
                if (query.isEmpty()) {
                    observeAllClients();
                } else {
                    repository.searchClients(query)
                            .observe(ClientListActivity.this, clients -> adapter.submitList(clients));
                }
            }
        });

        btnApplyFilter.setOnClickListener(v -> {
            String restriction = etFilterRestriction.getText().toString().trim();
            if (restriction.isEmpty()) {
                observeAllClients();
            } else {
                etSearchQuery.setText("");
                repository.filterByRestriction(restriction)
                        .observe(this, clients -> adapter.submitList(clients));
            }
        });

        btnClearFilter.setOnClickListener(v -> {
            etFilterRestriction.setText("");
            etSearchQuery.setText("");
            observeAllClients();
        });
    }

    private void showDatePicker() {
        DatePickerDialog datePickerDialog = new DatePickerDialog(
                this,
                (view, year, month, dayOfMonth) -> {
                    currentViewDate.set(year, month, dayOfMonth);
                    updateDateLabel();
                    observeCheckInsForDate(currentViewDate);
                },
                currentViewDate.get(Calendar.YEAR),
                currentViewDate.get(Calendar.MONTH),
                currentViewDate.get(Calendar.DAY_OF_MONTH)
        );
        datePickerDialog.show();
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish(); // Go back to previous screen
        return true;
    }

    private void updateDateLabel() {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
        tvCurrentDate.setText("Viewing: " + sdf.format(currentViewDate.getTime()));
    }

    private void observeAllClients() {
        repository.getAllClients()
                .observe(this, clients -> {
                    adapter.submitList(clients);
                    // Simple empty state toggle
                    findViewById(R.id.tvEmptyList).setVisibility(clients.isEmpty() ? View.VISIBLE : View.GONE);
                });
    }

    /**
     * Observes CheckInEvents for the selected date and updates the adapter.
     */
    private void observeCheckInsForDate(Calendar date) {
        Calendar start = (Calendar) date.clone();
        start.set(Calendar.HOUR_OF_DAY, 0);
        start.set(Calendar.MINUTE, 0);
        start.set(Calendar.SECOND, 0);
        start.set(Calendar.MILLISECOND, 0);

        Calendar end = (Calendar) date.clone();
        end.set(Calendar.HOUR_OF_DAY, 23);
        end.set(Calendar.MINUTE, 59);
        end.set(Calendar.SECOND, 59);

        repository.getCheckInsForDate(start.getTimeInMillis(), end.getTimeInMillis())
                .observe(this, checkIns -> {
                    Set<String> checkedInIds = new HashSet<>();
                    if (checkIns != null) {
                        for (CheckInEvent event : checkIns) {
                            checkedInIds.add(event.clientId);
                        }
                    }
                    // Update the adapter with the set of IDs for this specific date
                    adapter.setCheckedInClients(checkedInIds);
                });
    }

    private void openClientInfo(ClientEntity client) {
        Toast.makeText(this, "Opening details for: " + client.name, Toast.LENGTH_SHORT).show();
        Intent intent = new Intent(this, ClientInfoActivity.class);
        intent.putExtra("client_id", client.id);
        startActivity(intent);
    }
}
