package com.carrom.aimhelper;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.carrom.aimhelper.ui.VirtualCarromBoardView;

public class TestBoardActivity extends AppCompatActivity {

    private VirtualCarromBoardView virtualBoardView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_test_board);

        virtualBoardView = findViewById(R.id.virtualCarromBoardView);
        findViewById(R.id.btnResetVirtualBoard).setOnClickListener(v -> virtualBoardView.resetBoard());
    }

    @Override
    protected void onResume() {
        super.onResume();
        virtualBoardView.post(() -> virtualBoardView.calibrateOverlayBoundsToThisBoard());
    }
}
