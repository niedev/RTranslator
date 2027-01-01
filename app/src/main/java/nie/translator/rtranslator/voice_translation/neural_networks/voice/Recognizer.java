/*
 * Copyright (C) 2017 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copyFile of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package nie.translator.rtranslator.voice_translation.neural_networks.voice;

import android.content.Context;
import android.os.SystemClock;
import android.util.Log;

import com.github.houbb.opencc4j.util.ZhConverterUtil;

import org.w3c.dom.Document;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;
import java.io.IOException;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;
import ai.onnxruntime.extensions.OrtxPackage;
import nie.translator.rtranslator.Global;
import nie.translator.rtranslator.R;
import nie.translator.rtranslator.tools.CustomLocale;
import nie.translator.rtranslator.tools.ErrorCodes;
import nie.translator.rtranslator.tools.nn.TensorUtils;
import nie.translator.rtranslator.tools.nn.Utils;
import nie.translator.rtranslator.voice_translation.neural_networks.NeuralNetworkApi;
import nie.translator.rtranslator.voice_translation.neural_networks.translation.Translator;


public class Recognizer extends NeuralNetworkApi {
    private static final boolean LOG_PERF_DETAILS = false;
    private static final int MAX_TOKENS_PER_SECOND = 30;
    private static final int MAX_TOKENS = 445;   //if we generate more than this quantity of tokens for a transcription we have an error
    public static final String UNDEFINED_TEXT = "[(und)]";
    public static final ArrayList<Character> metaSymbols = new ArrayList<>(Arrays.asList('[', '(', '*'));
    private ArrayList<RecognizerListener> callbacks = new ArrayList<>();
    private ArrayList<RecognizerMultiListener> multiCallbacks = new ArrayList<>();
    private boolean recognizing = false;
    private ArrayDeque<DataContainer> dataToRecognize = new ArrayDeque<>();
    private final Object lock = new Object();
    private static final int[] SUPPRESSED_TOKENS = {
            // simple annotation symbols
            1, 2, 10, 14, 25, 26, 27,
            28, 29, 31, 59, 61, 62, 63, 90,
            91, 92, 93,
            // meta symbols: [, ], (, ), * (with and without space), the characters used to identify meta text, we will not suppress those
            /*58, 60, 542, 4183, 7, 8, 522, 9, 1853, */
            // special annotation symbols
            359, 503, 873, 893, 902,
            918, 922, 931, 1350, 1982, 2460, 2627, 3246, 3253,
            3268, 3536, 3846, 3961, 4667, 6585, 6647, 7273, 9061,
            9383, 10428, 10929, 11938, 12033, 12331, 12562, 13793, 14157, 14635,
            15265, 15618, 16553, 16604, 18362, 18956, 20075, 21675, 22520, 26130,
            26161, 26435, 28279, 29464, 31650, 32302, 32470, 36865, 42863, 47425,
            49870,
            // special control tokens
            50254, 50258, 50358, 50359, 50360, 50361, 50362
    };

    private static final int BLANK_TOKEN_ID = 220;
    private static final int EOS_TOKEN_ID = 50257;

    private static final String[] LANGUAGES = {
            "en",
            "zh",
            "de",
            "es",
            "ru",
            "ko",
            "fr",
            "ja",
            "pt",
            "tr",
            "pl",
            "ca",
            "nl",
            "ar",
            "sv",
            "it",
            "id",
            "hi",
            "fi",
            "vi",
            "he",
            "uk",
            "el",
            "ms",
            "cs",
            "ro",
            "da",
            "hu",
            "ta",
            "no",
            "th",
            "ur",
            "hr",
            "bg",
            "lt",
            "la",
            "mi",
            "ml",
            "cy",
            "sk",
            "te",
            "fa",
            "lv",
            "bn",
            "sr",
            "az",
            "sl",
            "kn",
            "et",
            "mk",
            "br",
            "eu",
            "is",
            "hy",
            "ne",
            "mn",
            "bs",
            "kk",
            "sq",
            "sw",
            "gl",
            "mr",
            "pa",
            "si",
            "km",
            "sn",
            "yo",
            "so",
            "af",
            "oc",
            "ka",
            "be",
            "tg",
            "sd",
            "gu",
            "am",
            "yi",
            "lo",
            "uz",
            "fo",
            "ht",
            "ps",
            "tk",
            "nn",
            "mt",
            "sa",
            "lb",
            "my",
            "bo",
            "tl",
            "mg",
            "as",
            "tt",
            "haw",
            "ln",
            "ha",
            "ba",
            "jw",
            "su",
    };
    private static final Map<String, String> whisperLanguagesCodes = new HashMap<>();

    private final int START_TOKEN_ID = 50258;
    private final int TRANSCRIBE_TOKEN_ID = 50359;
    private final int NO_TIMESTAMPS_TOKEN_ID = 50363;

    private OrtSession initSession;
    private OrtSession encoderSession;
    private OrtSession cacheInitSession;
    private OrtSession cacheInitBatchSession;
    private OrtSession decoderSession;
    private OrtSession detokenizerSession;
    private OrtEnvironment onnxEnv;
    private static ArrayList<CustomLocale> cachedHighQualityLanguages = null;


    public Recognizer(Global global, final boolean returnResultOnlyAtTheEnd, final NeuralNetworkApi.InitListener initListener) {
        this.global = global;
        //onnxEnv = OrtEnvironment.getEnvironment(OrtLoggingLevel.ORT_LOGGING_LEVEL_VERBOSE);
        onnxEnv = OrtEnvironment.getEnvironment();

        initializeWhisperLanguagesCodes(global);

        String modelInitPath = global.getFilesDir().getPath() + "/Whisper_initializer.onnx";
        String decoderPath = global.getFilesDir().getPath() + "/Whisper_decoder.onnx";
        String cacheInitPath = global.getFilesDir().getPath() + "/Whisper_cache_initializer.onnx";
        String cacheInitBatchPath = global.getFilesDir().getPath() + "/Whisper_cache_initializer_batch.onnx";
        String detokenizerPath = global.getFilesDir().getPath() + "/Whisper_detokenizer.onnx";

        new Thread(new Runnable() {
            @Override
            public void run() {
                String[] paths = {
                        modelInitPath, cacheInitPath, cacheInitBatchPath,
                        decoderPath, detokenizerPath
                };

                ExecutorService executor = Executors.newFixedThreadPool(6);
                List<CompletableFuture<OrtSession>> loads = new ArrayList<>(6);
                boolean initialized = false;

                // we load the models (in parallel)
                try {
                    // Submit ALL loads before waiting for any of them.
                    for (int i = 0; i < paths.length+1; i++) {
                        final int index = i;
                        loads.add(CompletableFuture.supplyAsync(() -> {
                            try {
                                // Load the encoder alongside the other models.
                                if (index == 5) {
                                    initializeEncoderSession();
                                    return encoderSession;
                                }

                                try (OrtSession.SessionOptions options = new OrtSession.SessionOptions()) {
                                    //options.registerCustomOpLibrary(OrtxPackage.getLibraryPath());
                                    options.setCPUArenaAllocator(false);
                                    options.setMemoryPatternOptimization(false);
                                    options.addConfigEntry("session.prepack.enable_parallel", "1");
                                    options.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.NO_OPT);
                                    // Custom op registration for the detokenizer.
                                    if (index == 4) {
                                        options.registerCustomOpLibrary(OrtxPackage.getLibraryPath());
                                    }
                                    return onnxEnv.createSession(paths[index], options);
                                }
                            } catch (OrtException e) {
                                throw new CompletionException(e);
                            }
                        }, executor));
                    }

                    // Wait for all six models before notifying the listener.
                    CompletableFuture.allOf(loads.toArray(new CompletableFuture<?>[0])).join();
                    initSession = loads.get(0).join();
                    cacheInitSession = loads.get(1).join();
                    cacheInitBatchSession = loads.get(2).join();
                    decoderSession = loads.get(3).join();
                    detokenizerSession = loads.get(4).join();

                    initialized = true;
                    initListener.onInitializationFinished();
                } catch (Exception e) {
                    if (!initialized) {
                        // Finish pending loads and close every successfully loaded session.
                        CompletableFuture.allOf(loads.toArray(new CompletableFuture<?>[0]))
                                .handle((result, error) -> null).join();

                        for (CompletableFuture<OrtSession> load : loads) {
                            if (!load.isCompletedExceptionally()) {
                                try {
                                    load.join().close();
                                } catch (OrtException closeFailure) {
                                    e.addSuppressed(closeFailure);
                                }
                            }
                        }

                        // The encoder method assigns this field before the other loads finish.
                        if (loads.size() == 6 && !loads.get(5).isCompletedExceptionally()) {
                            encoderSession = null;
                        }
                    }

                    e.printStackTrace();
                    initListener.onError(new int[]{ErrorCodes.ERROR_LOADING_MODEL}, 0);
                } finally {
                    executor.shutdown();
                }
            }
        }).start();
    }

    public static void initializeWhisperLanguagesCodes(Context context){
        if(whisperLanguagesCodes.isEmpty()) {
            DocumentBuilderFactory documentBuilderFactory = DocumentBuilderFactory.newInstance();
            try {
                DocumentBuilder documentBuilder = documentBuilderFactory.newDocumentBuilder();
                Document document = documentBuilder.parse(context.getResources().openRawResource(R.raw.whisper_supported_languages_all));
                NodeList listCode = document.getElementsByTagName("code");
                NodeList listCodeModel = document.getElementsByTagName("code_whisper");
                for (int i = 0; i < listCode.getLength(); i++) {
                    whisperLanguagesCodes.put(listCode.item(i).getTextContent(), listCodeModel.item(i).getTextContent());
                }
            } catch (IOException | SAXException | ParserConfigurationException e) {
                e.printStackTrace();
            }
        }
    }

    public static String getWhisperLanguageCode(String languageCode){
        String modelCode = whisperLanguagesCodes.get(languageCode);
        if (modelCode == null) {
            Log.e("error", "Error Converting Language code " + languageCode + " to Whisper code");
            return languageCode;
        } else {
            return modelCode;
        }
    }

    public void initializeEncoderSession() throws OrtException {
        // release of encoder session in case of a restart
        if(encoderSession != null){
            encoderSession.close();
        }

        // encoder session initialization
        String encoderPath = global.getFilesDir().getPath() + "/Whisper_encoder.onnx";
        try (OrtSession.SessionOptions encoderSessionOptions = new OrtSession.SessionOptions()) {
            //encoderSessionOptions.registerCustomOpLibrary(OrtxPackage.getLibraryPath());
            encoderSessionOptions.setCPUArenaAllocator(false);
            encoderSessionOptions.setMemoryPatternOptimization(false);
            encoderSessionOptions.setSymbolicDimensionValue("batch_size", 1);
            encoderSessionOptions.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.NO_OPT);
            encoderSession = onnxEnv.createSession(encoderPath, encoderSessionOptions);
        }
    }

    /**
     * Recognizes the speech audio. This method should be called every time a chunk of byte buffer
     * is returned from onVoice.
     *
     * @param data The audio data.
     */
    public void recognize(final float[] data, int beamSize, final CustomLocale language) {
        new Thread("recognizer"){
            @Override
            public void run() {
                super.run();
                synchronized (lock) {
                    Log.e("recognizer","recognizingCalled");
                    if (data != null) {
                        dataToRecognize.addLast(new DataContainer(data, beamSize, language));
                        if (dataToRecognize.size() >= 1 && !recognizing) {
                            recognize();
                        }
                    }
                }
            }
        }.start();
    }

    public void recognize(final float[] data, int beamSize, final CustomLocale language1, final CustomLocale language2) {
        new Thread("recognizer"){
            @Override
            public void run() {
                super.run();
                synchronized (lock) {
                    Log.e("recognizer","recognizingCalled");
                    if (data != null) {
                        dataToRecognize.addLast(new DataContainer(data, beamSize, language1, language2));
                        if (dataToRecognize.size() >= 1 && !recognizing) {
                            recognize();
                        }
                    }
                }
            }
        }.start();
    }

    private void recognize() {
        recognizing = true;
        DataContainer data = dataToRecognize.pollFirst();
        if (initSession != null && encoderSession != null && cacheInitSession != null && decoderSession != null && detokenizerSession != null) {
            if (data != null) {
                //we convert data in an audioTensor and start the transcription
                try {
                    FloatBuffer floatAudioDataBuffer = FloatBuffer.wrap(data.data);
                    OnnxTensor audioTensor = OnnxTensor.createTensor(onnxEnv, floatAudioDataBuffer, TensorUtils.tensorShape(1L, (long) data.data.length));

                    // if we generate more than this number of tokens it means that we have an infinite loop due to the fact that the sound cannot be transcribed with the language selected
                    int maxTokens = (int) ((data.data.length / (float) Recorder.SAMPLE_RATE_CANDIDATES[0]) * MAX_TOKENS_PER_SECOND);
                    if(maxTokens > MAX_TOKENS){
                        maxTokens = MAX_TOKENS;
                    }
                    boolean execution1HitMaxLength = false;
                    boolean execution2HitMaxLength = false;

                    //execution of pre ops
                    long time = System.currentTimeMillis();
                    long startTimeInMs = SystemClock.elapsedRealtime();
                    Map initInputs = (Map) (new LinkedHashMap());
                    initInputs.put("audio_pcm", audioTensor);
                    OrtSession.Result outputsInit = initSession.run(initInputs);
                    OnnxTensor outputInit = (OnnxTensor) outputsInit.get(0);
                    if(LOG_PERF_DETAILS) android.util.Log.i("performance", "pre ops done in: " + (System.currentTimeMillis()-time) + "ms");
                    audioTensor.close();

                    //execution of the encoder
                    Map inputs = (Map) (new LinkedHashMap());
                    inputs.put("input_features", outputInit);
                    OrtSession.Result outputs = encoderSession.run(inputs);
                    OnnxTensor outputEncoder = (OnnxTensor) outputs.get(0);
                    if(LOG_PERF_DETAILS) android.util.Log.i("performance", "Encoder done in: " + (SystemClock.elapsedRealtime() - startTimeInMs) + "ms");

                    //execution of decoder
                    final int eos = 50257;
                    ArrayList<Integer> completeOutput = new ArrayList<Integer>();
                    ArrayList<Integer> completeOutput2 = new ArrayList<Integer>();
                    double outputProbability1 = 0;
                    double outputProbability2 = 0;
                    boolean finished1 = false;
                    boolean finished2 = false;
                    long initialTime;

                    OnnxTensor inputIDsTensor = null;
                    OnnxTensor decoderOutput = null;
                    Map<String, OnnxTensor> decoderInput = new HashMap<String, OnnxTensor>();
                    float[][][] value = null;
                    float[] outputValues = null;
                    float[] outputValues2 = null;
                    int batchSize = 1;

                    if(data.language2 != null){
                        batchSize = 2;
                    }

                    //We prepare the cache initializer input and execute it
                    Map<String, OnnxTensor> initInput = new HashMap<String, OnnxTensor>();
                    OrtSession.Result initResult = null;
                    if(batchSize == 1) {
                        initInput.put("encoder_hidden_states", outputEncoder);
                        time = System.currentTimeMillis();
                        initResult = cacheInitSession.run(initInput);
                        if(LOG_PERF_DETAILS) android.util.Log.i("performance", "Cache initialization done in: " + (System.currentTimeMillis() - time) + "ms");
                    }else{
                        long timeInner = System.currentTimeMillis();
                        float[][] outputEncoderValue = ((float[][][]) outputEncoder.getValue())[0];
                        if(LOG_PERF_DETAILS) android.util.Log.i("performance", "Encoder batch extract done in: " + (System.currentTimeMillis()-timeInner) + "ms");
                        timeInner = System.currentTimeMillis();
                        float[][][] outputEncoderFlatBatched = TensorUtils.batchTensor(outputEncoderValue, 2);
                        if(LOG_PERF_DETAILS) android.util.Log.i("performance", "Encoder batch batching done in: " + (System.currentTimeMillis()-timeInner) + "ms");
                        timeInner = System.currentTimeMillis();
                        OnnxTensor outputEncoderBatched = TensorUtils.createFloatTensor(onnxEnv, outputEncoderFlatBatched, new long[]{2, outputEncoderValue.length, outputEncoderValue[0].length}, new long[]{0});
                        if(LOG_PERF_DETAILS) android.util.Log.i("performance", "Encoder batch creation done in: " + (System.currentTimeMillis()-timeInner) + "ms");
                        initInput.put("encoder_hidden_states", outputEncoderBatched);
                        time = System.currentTimeMillis();
                        initResult = cacheInitBatchSession.run(initInput);
                        outputEncoderBatched.close();
                        if(LOG_PERF_DETAILS) android.util.Log.i("performance", "Cache initialization done in: " + (System.currentTimeMillis() - time) + "ms");
                    }

                    //We start the iterative execution of the decoder
                    OrtSession.Result result = null;
                    OrtSession.Result oldResult = null;
                    int max = -1;
                    int max2 = eos;
                    boolean isFirstIteration = true;  //It is used to avoid closing initialResult
                    int j = 1;
                    //first we run the decoder with the first 3 fixed values (START_TOKEN_ID, languageID, TRANSCRIBE_TOKEN_ID, NO_TIMESTAMPS_TOKEN_ID)
                    int languageID = getLanguageID(data.language.getCompleteCode());
                    int languageID2 = -1;
                    if(batchSize == 2){
                        languageID2 = getLanguageID(data.language2.getCompleteCode());
                    }
                    int[] decoderInitialInputIDs = {START_TOKEN_ID, languageID, TRANSCRIBE_TOKEN_ID, NO_TIMESTAMPS_TOKEN_ID};
                    int[] decoderInitialInputIDs2 = {START_TOKEN_ID, languageID2, TRANSCRIBE_TOKEN_ID, NO_TIMESTAMPS_TOKEN_ID};
                    
                    while (!(max == eos && max2 == eos)) {
                        initialTime = System.currentTimeMillis();
                        time = System.currentTimeMillis();
                        if (j <= 4) {
                            if(batchSize == 1) {
                                inputIDsTensor = TensorUtils.convertIntArrayToTensor(onnxEnv, new int[]{decoderInitialInputIDs[j-1]});
                            }else{
                                inputIDsTensor = TensorUtils.convertIntArrayToTensor(onnxEnv, new int[]{decoderInitialInputIDs[j-1], decoderInitialInputIDs2[j-1]}, new long[]{2,1});
                            }
                        }
                        //We prepare the decoder input
                        decoderInput = new HashMap<String, OnnxTensor>();
                        decoderInput.put("input_ids", inputIDsTensor);
                        OnnxTensor decoderPastTensor = null;
                        if (isFirstIteration) {
                            long[] shape = {batchSize, 12, 0, 64};
                            decoderPastTensor = TensorUtils.createFloatTensorWithSingleValue(onnxEnv, 0, shape);
                            for (int i = 0; i < 12; i++) {
                                decoderInput.put("past_key_values." + i + ".decoder.key", decoderPastTensor);
                                decoderInput.put("past_key_values." + i + ".decoder.value", decoderPastTensor);
                                decoderInput.put("past_key_values." + i + ".encoder.key", (OnnxTensor) initResult.get("present." + i + ".encoder.key").get());
                                decoderInput.put("past_key_values." + i + ".encoder.value", (OnnxTensor) initResult.get("present." + i + ".encoder.value").get());
                            }
                            isFirstIteration = false;
                        } else {
                            for (int i = 0; i < 12; i++) {
                                decoderInput.put("past_key_values." + i + ".decoder.key", (OnnxTensor) result.get("present." + i + ".decoder.key").get());
                                decoderInput.put("past_key_values." + i + ".decoder.value", (OnnxTensor) result.get("present." + i + ".decoder.value").get());
                                decoderInput.put("past_key_values." + i + ".encoder.key", (OnnxTensor) initResult.get("present." + i + ".encoder.key").get());
                                decoderInput.put("past_key_values." + i + ".encoder.value", (OnnxTensor) initResult.get("present." + i + ".encoder.value").get());
                            }
                        }
                        oldResult = result;
                        if(LOG_PERF_DETAILS) android.util.Log.i("performance", "pre-execution of " + j + "th word done in: " + (System.currentTimeMillis() - time) + "ms");
                        time = System.currentTimeMillis();
                        //execution of decoder (with cache)
                        result = decoderSession.run(decoderInput);
                        if(LOG_PERF_DETAILS) android.util.Log.i("performance", "execution of " + j + "th word done in: " + (System.currentTimeMillis() - time) + "ms");
                        time = System.currentTimeMillis();

                        if (oldResult != null) {
                            oldResult.close(); //serve a rilasciare la memoria occupata dal risultato (altrimenti di accumula e aumenta molto)
                            if(LOG_PERF_DETAILS) android.util.Log.i("performance", "release RAM of " + j + "th word done in: " + (System.currentTimeMillis() - time) + "ms");
                        }
                        inputIDsTensor.close();
                        if(decoderPastTensor != null) decoderPastTensor.close();

                        // if we are generating the first 4 special tokens, we calculate eventual scores and skip directly to the next iteration
                        if (j < 4) {
                            if (j == 1 && batchSize == 2) {
                                // The score of the logit of the selected language (the one that we will forcefully pass later) represents how much confident the model is that the input audio
                                // belongs to that language token.
                                // This is the result of the fact that in this iteration, the Whisper built in language detection takes place,
                                // producing logits that represent the probability distribution of the possible languages of the audio input.
                                // In the future I will update the language detection to take full advantage of this feature, but for now this
                                // will determine how much Whisper is confident on the fact that the audio belongs to the passed language.
                                decoderOutput = (OnnxTensor) result.get("logits").get();
                                value = (float[][][]) decoderOutput.getValue();

                                float[] languageLogits = value[0][0];

                                double logSumExp = Utils.logSumExpFast(languageLogits);

                                outputProbability1 += languageLogits[languageID] - logSumExp;
                                outputProbability2 += languageLogits[languageID2] - logSumExp;
                            }

                            j++;
                            continue;
                        }

                        //we extract the logits and the highest value
                        decoderOutput = (OnnxTensor) result.get("logits").get();
                        value = (float[][][]) decoderOutput.getValue();
                        outputValues = value[0][0];

                        if(!finished1) {
                            suppressTokens(outputValues, j == 4);
                            max = Utils.getIndexOfLargest(outputValues);
                            completeOutput.add(max);
                        }
                        if(batchSize == 2){
                            outputValues2 = value[1][0];
                            if(!finished2) {
                                suppressTokens(outputValues2, j == 4);
                                max2 = Utils.getIndexOfLargest(outputValues2);
                                completeOutput2.add(max2);
                            }
                        }
                        //We prepare the inputs for the next iteration
                        if(batchSize == 1) {
                            inputIDsTensor = TensorUtils.convertIntArrayToTensor(onnxEnv, new int[]{max});
                        }else{
                            inputIDsTensor = TensorUtils.convertIntArrayToTensor(onnxEnv, new int[]{max, max2}, new long[]{2,1});
                        }

                        if(batchSize == 2){
                            //we calculate and update the probabilities of the two output sentences
                            if (!finished1) {
                                outputProbability1 += outputValues[max] - Utils.logSumExpFast(outputValues);
                            }
                            if (!finished2) {
                                outputProbability2 += outputValues2[max2] - Utils.logSumExpFast(outputValues2);
                            }
                        }

                        // The first three decoder calls consume prompt tokens, not speech.
                        if (WhisperLimit.reached(j, decoderInitialInputIDs.length, maxTokens, MAX_TOKENS)) {
                            if (!finished1 && max != eos) {
                                Log.e("recognizer", "execution1 Hit Max Length");
                                execution1HitMaxLength = true;
                                max = eos;
                            }
                            if (batchSize == 2 && !finished2 && max2 != eos) {
                                Log.e("recognizer", "execution2 Hit Max Length");
                                execution2HitMaxLength = true;
                                max2 = eos;
                            }
                        }

                        if(max == eos){
                            finished1 = true;
                        }
                        if(max2 == eos){
                            finished2 = true;
                        }
                        if(LOG_PERF_DETAILS) android.util.Log.i("performance", "post-execution of" + j + "th word done in: " + (System.currentTimeMillis() - time) + "ms");
                        if(LOG_PERF_DETAILS) android.util.Log.i("performance", "Generation of" + j + "th word done in: " + (System.currentTimeMillis() - initialTime) + "ms");

                        j++;
                    }

                    if(batchSize == 2) {
                        //we normalize the scores based on the number of tokens of the respective sequence
                        outputProbability1 = outputProbability1 / completeOutput.size() + 1;
                        outputProbability2 = outputProbability2 / completeOutput2.size() + 1;
                    }

                    //execution of the detokenizer
                    Map detokenizerInputs = (Map) (new LinkedHashMap());
                    if(batchSize == 1) {
                        String finalText = UNDEFINED_TEXT;
                        if(!execution1HitMaxLength) {
                            int[] sequences = completeOutput.stream().mapToInt(i -> i).toArray();
                            detokenizerInputs.put("sequences", TensorUtils.createInt32Tensor(onnxEnv, sequences, new long[]{1, 1, sequences.length}));
                            OrtSession.Result detokenizerOutputs = this.detokenizerSession.run(detokenizerInputs);
                            Object finalTextResult = detokenizerOutputs.get(0).getValue();
                            finalText = ((String[][]) finalTextResult)[0][0];
                            detokenizerOutputs.close();
                        }

                        finalText = correctText(finalText, data.language);
                        if(WhisperLocale.usesTraditionalScript(data.language.getCompleteCode())){
                            //we translate the result from simplified Chinese to traditional
                            finalText = ZhConverterUtil.toTraditional(finalText);
                        }
                        android.util.Log.i("recognizer_result", "result: " + finalText);
                        android.util.Log.i("recognizer_score", "score: " + outputProbability1);

                        notifyResult(finalText, data.language, outputProbability1, true);

                    }else{
                        String firstText = UNDEFINED_TEXT;
                        if(!execution1HitMaxLength) {
                            int[] sequence1 = completeOutput.stream().mapToInt(i -> i).toArray();
                            detokenizerInputs.put("sequences", OnnxTensor.createTensor(onnxEnv, IntBuffer.wrap(sequence1), TensorUtils.tensorShape(1, 1, sequence1.length)));
                            OrtSession.Result detokenizerOutputs = this.detokenizerSession.run(detokenizerInputs);
                            Object firstTextResult = detokenizerOutputs.get(0).getValue();
                            firstText = ((String[][]) firstTextResult)[0][0];
                            detokenizerOutputs.close();
                        }

                        String secondText = UNDEFINED_TEXT;
                        if(!execution2HitMaxLength) {
                            int[] sequence2 = completeOutput2.stream().mapToInt(i -> i).toArray();
                            detokenizerInputs = (Map) (new LinkedHashMap());
                            detokenizerInputs.put("sequences", OnnxTensor.createTensor(onnxEnv, IntBuffer.wrap(sequence2), TensorUtils.tensorShape(1, 1, sequence2.length)));
                            OrtSession.Result detokenizerOutputs2 = this.detokenizerSession.run(detokenizerInputs);
                            Object secondTextResult = detokenizerOutputs2.get(0).getValue();
                            secondText = ((String[][]) secondTextResult)[0][0];
                            detokenizerOutputs2.close();
                        }

                        firstText = correctText(firstText, data.language);
                        if(WhisperLocale.usesTraditionalScript(data.language.getCompleteCode())){
                            //we translate the result from simplified Chinese to traditional
                            firstText = ZhConverterUtil.toTraditional(firstText);
                        }
                        secondText = correctText(secondText, data.language2);
                        if(WhisperLocale.usesTraditionalScript(data.language2.getCompleteCode())){
                            //we translate the result from simplified Chinese to traditional
                            secondText = ZhConverterUtil.toTraditional(secondText);
                        }

                        android.util.Log.i("result", "result 1: " + firstText);
                        android.util.Log.i("result", "result 2: " + secondText);
                        android.util.Log.i("result", "score 1: " + outputProbability1);
                        android.util.Log.i("result", "score 2: " + outputProbability2);

                        notifyMultiResult(firstText, data.language, outputProbability1, secondText, data.language2, outputProbability2);
                    }
                    //closing all results
                    outputs.close();
                    outputsInit.close();
                    initResult.close();
                    if (result != null) {
                        result.close();
                    }

                    android.util.Log.i("performance", "SPEECH RECOGNITION DONE IN: " + (SystemClock.elapsedRealtime() - startTimeInMs) + "ms");

                } catch (Exception e) {
                    e.printStackTrace();
                    notifyError(new int[]{ErrorCodes.ERROR_EXECUTING_MODEL}, 0);
                }
            }
        }
        if (!dataToRecognize.isEmpty()){
            recognize();
        }else {
            recognizing = false;
        }
    }

    /**
     * We exclude some special tokens from the logits like in the official inference implementation of whisper
     * @param logits
     * @param firstTextToken
     */
    private static void suppressTokens(float[] logits, boolean firstTextToken) {
        for (int token : SUPPRESSED_TOKENS) {
            logits[token] = Float.NEGATIVE_INFINITY;
        }

        if (firstTextToken) {
            logits[BLANK_TOKEN_ID] = Float.NEGATIVE_INFINITY;
            logits[EOS_TOKEN_ID] = Float.NEGATIVE_INFINITY;
        }
    }

    private String correctText(String text, CustomLocale language){
        String correctedText = text;

        //sometimes, even if timestamps are deactivated, Whisper insert those anyway (es. <|0.00|>), so we remove eventual timestamps
        String regex = "<\\|[^>]*\\|> ";    //with this regex we remove all substrings of the form "<|something|> "
        correctedText = correctedText.replaceAll(regex, "");

        //we remove eventual white space from both ends of the text
        correctedText = correctedText.trim();

        if(correctedText.length() >= 2) {
            //if the correctedText start with a lower case letter we make it upper case
            char firstChar = correctedText.charAt(0);
            if (Character.isLowerCase(firstChar)) {
                StringBuilder sb = new StringBuilder(correctedText);
                sb.setCharAt(0, Character.toUpperCase(firstChar));
                correctedText = sb.toString();
            }
            //if the correctedText contains a "..." we remove it
            correctedText = correctedText.replace("...", "");
        }
        return PersianTranscript.normalize(correctedText, language.getLocale().getLanguage());
    }

    // this method returns only the languages of Whisper-small that have a minimum quality (wer <= 37%)
    // LANGUAGES instead contains all languages supported by Whisper and it is needed for generating the language ID
    public static ArrayList<CustomLocale> getSupportedLanguages(Context context, boolean qualityLow) {
        long time = System.currentTimeMillis();
        ArrayList<CustomLocale> languages = new ArrayList<>();
        if(!qualityLow) {
            DocumentBuilderFactory documentBuilderFactory = DocumentBuilderFactory.newInstance();
            try {
                if(cachedHighQualityLanguages != null){
                    languages = cachedHighQualityLanguages;
                }else {
                    DocumentBuilder documentBuilder = documentBuilderFactory.newDocumentBuilder();
                    Document document = documentBuilder.parse(context.getResources().openRawResource(R.raw.whisper_supported_languages));
                    NodeList list = document.getElementsByTagName("code");
                    for (int i = 0; i < list.getLength(); i++) {
                        languages.add(CustomLocale.getInstance(context, list.item(i).getTextContent()));
                    }
                }
            } catch (IOException | SAXException | ParserConfigurationException e) {
                e.printStackTrace();
            }
        }else{
            for (String language : LANGUAGES) {
                languages.add(CustomLocale.getInstance(context, language));
            }
        }
        android.util.Log.i("performance_lang", "Recognizer language loading: " + (System.currentTimeMillis() - time) + "ms");
        return languages;
    }

    public void stop(){
        dataToRecognize.clear();
    }

    public void destroy() {
        // all the resources are released here
        try {
            initSession.close();
        } catch (Exception e){
            e.printStackTrace();
        }
        try {
            encoderSession.close();
        } catch (Exception e){
            e.printStackTrace();
        }
        try {
            cacheInitSession.close();
        } catch (Exception e){
            e.printStackTrace();
        }
        try {
            cacheInitBatchSession.close();
        } catch (Exception e){
            e.printStackTrace();
        }
        try {
            decoderSession.close();
        } catch (Exception e){
            e.printStackTrace();
        }
        try {
            detokenizerSession.close();
        } catch (Exception e){
            e.printStackTrace();
        }
    }

    public int getLanguageID(String language){
        language = WhisperLocale.whisperCode(language);
        if(language.length() > 2){
            language = getWhisperLanguageCode(language);
        }
        for (int i = 0; i < LANGUAGES.length; i++) {
            if (LANGUAGES[i].equals(language)) {
                return START_TOKEN_ID + i + 1;
            }
        }
        Log.e("error", "Error Converting Language code " + language + " to Whisper code");
        return -1;
    }

    public void addCallback(final RecognizerListener callback) {
        callbacks.add(callback);
    }

    public void removeCallback(RecognizerListener callback) {
        callbacks.remove(callback);
    }

    public void addMultiCallback(final RecognizerMultiListener callback) {
        multiCallbacks.add(callback);
    }

    public void removeMultiCallback(RecognizerMultiListener callback) {
        multiCallbacks.remove(callback);
    }

    private void notifyResult(String text, CustomLocale language, double confidenceScore, boolean isFinal) {
        for (int i = 0; i < callbacks.size(); i++) {
            callbacks.get(i).onSpeechRecognizedResult(text, language, confidenceScore, isFinal);
        }
    }

    private void notifyMultiResult(String text1, CustomLocale language1, double confidenceScore1, String text2, CustomLocale language2, double confidenceScore2) {
        for (int i = 0; i < multiCallbacks.size(); i++) {
            multiCallbacks.get(i).onSpeechRecognizedResult(text1, language1, confidenceScore1, text2, language2, confidenceScore2);
        }
    }

    private void notifyError(int[] reasons, long value) {
        for (int i = 0; i < callbacks.size(); i++) {
            callbacks.get(i).onError(reasons, value);
        }
        for (int i = 0; i < multiCallbacks.size(); i++) {
            multiCallbacks.get(i).onError(reasons, value);
        }
    }


    private static class DataContainer{
        private float[] data;
        private CustomLocale language;
        private CustomLocale language2;
        private int beamSize;

        private DataContainer(float[] data, int beamSize, CustomLocale language){
            this.data = data;
            this.beamSize = beamSize;
            this.language = language;
        }

        private DataContainer(float[] data, int beamSize, CustomLocale language1, CustomLocale language2){
            this.data = data;
            this.beamSize = beamSize;
            this.language = language1;
            this.language2 = language2;
        }
    }
}
