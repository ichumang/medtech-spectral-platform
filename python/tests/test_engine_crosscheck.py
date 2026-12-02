"""The Java engine against independent implementations: numpy.fft and
scipy.signal (vectors written by `make golden`)."""

import numpy as np 
import pytest
from scipy import signal


@pytest.mark.req("ENG-01", "ENG-11")
def test_fft_matches_numpy(golden):
    for case in golden["fft"]:
        x = np.asarray(case["re"]) + 1j * np.asarray(case["im"])
        java = np.asarray(case["out_re"]) + 1j * np.asarray(case["out_im"])
        ref = np.fft.fft(x)
        err = np.max(np.abs(java - ref))
        assert err <= 1e-12 * np.sum(np.abs(x)) + 1e-14, (case["n"], err)


@pytest.mark.req("ENG-07", "ENG-11")
def test_welch_matches_scipy(golden):
    for case in golden["welch"]:
        f, p = signal.welch(np.asarray(case["x"]), fs=case["fs"], window="hann", nperseg=case["nperseg"],
                            noverlap=case["noverlap"], nfft=case["nfft"], detrend="constant",
                            scaling="density", average="mean")
        assert np.allclose(case["freq"], f, rtol=0, atol=1e-12)
        assert np.allclose(case["psd"], p, rtol=1e-10, atol=1e-15 * p.max())


@pytest.mark.req("ENG-06", "ENG-11")
def test_windows_match_scipy(golden):
    w = golden["windows"]
    assert np.allclose(w["hann_periodic_64"], signal.get_window("hann", 64, fftbins=True), atol=1e-15)
    assert np.allclose(w["hann_symmetric_65"], signal.windows.hann(65, sym=True), atol=1e-15)
    assert np.allclose(w["hamming_periodic_64"], signal.get_window("hamming", 64, fftbins=True), atol=1e-15)
    assert np.allclose(w["blackmanharris_periodic_64"], signal.get_window("blackmanharris", 64, fftbins=True),
                       atol=1e-15)
