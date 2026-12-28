package br.fmu.projetoasthmaspace.Presentation.ActivityView;

import android.os.Bundle;
import br.fmu.projetoasthmaspace.databinding.ActivityAjudaBinding;

public class AjudaActivity extends BaseActivity  {

    private ActivityAjudaBinding binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityAjudaBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.btnVoltar.setOnClickListener(v -> finish());
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        binding = null;
    }
}

